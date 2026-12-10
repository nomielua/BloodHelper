package ru.bloodhelper.client.music;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Background Windows/MPRIS media connection. No automatic playback commands. */
public final class MediaService implements AutoCloseable {
    private static final long STALE_NANOS = TimeUnit.SECONDS.toNanos(20);
    private final MediaBridgePlatform platform;
    private final boolean supported;
    private final Object lifecycle = new Object();
    private volatile boolean closed;
    private volatile boolean enabled;
    private volatile boolean controlsAllowed = true;
    private volatile Session session;
    /** A replacement bridge waits off-thread until its predecessor has restored/released audio. */
    private Session lastSession;
    private volatile MediaSnapshot snapshot = MediaSnapshot.empty();
    private volatile String status;
    private volatile String diagnostic = "";
    private volatile String preferredSource = "";
    private volatile MediaSources sources = MediaSources.empty();
    private volatile LocalMusicController localMusic;
    private long nextSeekRequest;
    private long nextVolumeRequest;
    private long nextFavoriteRequest;
    private final PendingMediaFavorite pendingFavorite = new PendingMediaFavorite();
    private final PendingMediaVolume pendingVolume = new PendingMediaVolume();
    private final PendingMediaSeek pendingSeek = new PendingMediaSeek();
    private final PendingMediaPlayback pendingPlayback = new PendingMediaPlayback();
    private volatile MediaDuckingIntent ducking = MediaDuckingIntent.create(1, false, 60);
    private volatile long duckingUpdatedNanos;
    private Object duckingContext;
    private long duckingEpoch = 1;

    public MediaService() { this(MediaBridgePlatform.current()); }
    MediaService(MediaBridgePlatform platform) {
        this.platform = java.util.Objects.requireNonNull(platform);
        supported = platform != MediaBridgePlatform.UNSUPPORTED;
        status = supported ? "stopped" : "unsupported_os";
    }
    public boolean localSelected() { return LocalMusicController.SOURCE.equals(preferredSource); }
    public LocalMusicController localMusic() {
        synchronized (lifecycle) {
            if (localMusic == null) localMusic = new LocalMusicController(net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getConfigDir().resolve("bloodhelper/local-music.json"));
            localMusic.setSuspended(!controlsAllowed);
            return localMusic;
        }
    }
    public void start() { setEnabled(true); }

    /** Transient owner restriction; library/source/volume preferences remain unchanged. */
    public void setControlsAllowed(boolean value) {
        synchronized (lifecycle) {
            if (controlsAllowed == value) return;
            controlsAllowed = value;
            if (localMusic != null) localMusic.setSuspended(!value);
            if (!value) {
                if (session != null) session.commands.clear();
                pendingSeek.clear(); pendingVolume.clear(); pendingFavorite.clear();
            }
        }
    }
    public void suspendPlayback() {
        setControlsAllowed(false); setEnabled(false);
        // Local playback can have started while metadata polling was already off.
        synchronized (lifecycle) { if (localMusic != null) localMusic.player().stop(); }
    }

    /** Idempotent module toggle. Never waits for process startup, shutdown, or a worker join. */
    public void setEnabled(boolean value) {
        Session previous;
        Session next;
        synchronized (lifecycle) {
            if (closed || enabled == value) return;
            enabled = value;
            previous = session;
            next = value && supported && !localSelected() ? new Session(snapshot.revision(), lastSession) : null;
            if (next != null) lastSession = next;
            session = next;
            if (!value) {
                if (localMusic != null) localMusic.player().stop();
                sources = MediaSources.empty();
                snapshot = emptyAfter(snapshot); pendingSeek.clear(); pendingVolume.clear(); pendingFavorite.clear();
                ducking = new MediaDuckingIntent(ducking.epoch(), false, ducking.remainingThousandths());
            }
            diagnostic = "";
            status = !supported ? "unsupported_os" : value ? "starting" : "stopped";
        }
        if (previous != null) previous.stop();
        if (next != null) next.worker.start();
    }

    public MediaSources sources() {
        var apps = new java.util.ArrayList<>(sources.apps());
        apps.add(new MediaSources.Source(LocalMusicController.SOURCE, localMusic != null && localMusic.player().snapshot().playing()));
        return new MediaSources(apps, localSelected() ? LocalMusicController.SOURCE : sources.activeId());
    }
    public String preferredSource() { return preferredSource; }
    /** Reconnect off-thread; queued commands and pending gestures never cross application changes. */
    public void setPreferredSource(String value) {
        String clean = MediaSources.cleanId(value);
        Session previous, next;
        synchronized (lifecycle) {
            if (closed || preferredSource.equals(clean)) return;
            preferredSource = clean;
            if (localMusic != null) localMusic.player().stop();
            previous = session;
            snapshot = emptyAfter(snapshot);
            pendingSeek.clear(); pendingVolume.clear(); pendingFavorite.clear();
            next = enabled && supported && !localSelected() ? new Session(snapshot.revision(), lastSession) : null;
            if (next != null) lastSession = next;
            session = next;
            status = !supported ? "unsupported_os" : enabled ? "starting" : "stopped";
            diagnostic = "";
        }
        if (previous != null) previous.stop();
        if (next != null) next.worker.start();
    }

    /** Cached immutable observation; four updates per second plus immediate command responses. */
    public MediaSnapshot snapshot() {
        if (localSelected()) return localMusic == null ? MediaSnapshot.empty() : localMusic.player().snapshot();
        synchronized (lifecycle) {
            long now = System.nanoTime();
            MediaSnapshot visible = pendingPlayback.view(snapshot, now);
            long position = pendingSeek.base(snapshot, now);
            return position != snapshot.playbackPosition(now) ? visible.withPlayback(position, visible.playing(), now) : visible;
        }
    }
    public boolean isSupported() { return supported; }
    public boolean isEnabled() { return enabled && !closed; }
    /** stopped, unsupported_os, starting, no_session, playing, paused, or unavailable. */
    public String status() { return localSelected() ? localMusic == null ? "no_session" : localMusic.player().status() : status; }
    /** Optional bounded diagnostic. Media titles are never intentionally included. */
    public String diagnostic() { return localSelected() && localMusic != null ? localMusic.player().error() : diagnostic; }
    public void playPause() {
        if (!controlsAllowed || closed) return;
        if (localSelected()) { localMusic().player().toggle(); return; }
        synchronized (lifecycle) {
            if (offer("toggle")) pendingPlayback.toggle(snapshot, System.nanoTime());
        }
    }
    public void next() { if (!controlsAllowed || closed) return; if (localSelected()) localMusic().next(1); else offer("next"); }
    public void previous() { if (!controlsAllowed || closed) return; if (localSelected()) localMusic().next(-1); else offer("previous"); }

    public boolean favoritePending() {
        if (localSelected()) return localMusic != null && localMusic.busy();
        synchronized (lifecycle) { return pendingFavorite.active(snapshot, System.nanoTime()); }
    }

    /** No player IO on the render thread, and no implicit unlike operation. */
    public long addFavorite(String expectedTrack) {
        if (!controlsAllowed || closed) return 0;
        if (localSelected()) return localMusic().favorite(expectedTrack);
        synchronized (lifecycle) {
            Session active = session;
            if (active == null || !active.active() || pendingFavorite.active(snapshot, System.nanoTime())) return 0;
            Process connection = active.process;
            if (connection == null || !connection.isAlive()) return 0;
            MediaFavoriteCommand command = MediaFavoriteCommand.create(snapshot, expectedTrack, ++nextFavoriteRequest);
            if (command == null) return 0;
            long now = System.nanoTime();
            if (!active.commands.offer(new Command(command.encode(), now, connection, CommandKind.FAVORITE, command.trackToken()))) return 0;
            pendingFavorite.queued(command, now);
            return command.requestId();
        }
    }

    /** Main-thread intent only: the bridge owns baselines, fades and guarded restoration.
     * A 1 s heartbeat renews a short native lease; a stalled/disconnected game cannot leave
     * an otherwise responsive bridge attenuating indefinitely. No native player work runs here. */
    public void setDucking(boolean active, double reductionPercent, Object context) {
        if (localMusic != null) localMusic.player().ducking(active ? 1 - Math.clamp(reductionPercent, 0, 100) / 100 : 1);
        synchronized (lifecycle) {
            if (closed) return;
            if (duckingContext != context || active && !ducking.active()) {
                duckingContext = context;
                duckingEpoch = duckingEpoch == Long.MAX_VALUE ? 1 : duckingEpoch + 1;
            }
            MediaDuckingIntent next = MediaDuckingIntent.create(duckingEpoch, active, reductionPercent);
            if (!next.equals(ducking)) ducking = next;
            duckingUpdatedNanos = System.nanoTime();
        }
    }

    /** Returns a queued request id, not success. The next observation carries the selected player's result. */
    public long seekTo(long positionMs, String expectedTrack) {
        if (!controlsAllowed || closed) return 0;
        if (localSelected()) return localMusic().player().seek(positionMs, expectedTrack);
        synchronized (lifecycle) {
            Session active = session;
            if (active == null || !active.active()) return 0;
            Process connection = active.process;
            if (connection == null || !connection.isAlive()) return 0;
            MediaSeekCommand seek = MediaSeekCommand.create(snapshot, expectedTrack, ++nextSeekRequest, positionMs);
            if (seek == null) return 0;
            // A newer explicit position replaces an unsent seek; transport buttons retain their order.
            active.commands.removeIf(command -> command.kind() == CommandKind.SEEK);
            if (!active.commands.offer(new Command(seek.encode(), System.nanoTime(), connection, CommandKind.SEEK, seek.trackToken()))) return 0;
            pendingSeek.queued(seek, System.nanoTime());
            return seek.requestId();
        }
    }

    /** Explicit user action only; adjusts the selected application's audio sessions, never the endpoint. */
    public boolean setVolume(double volume) {
        synchronized (lifecycle) { return setVolume(volume, snapshot().volumeTargetToken()); }
    }

    /** Bind a drag gesture to the application observed when it began. */
    public boolean setVolume(double volume, String expectedTargetToken) {
        if (!controlsAllowed || closed) return false;
        if (localSelected()) {
            boolean accepted = localMusic().player().volume(volume, expectedTargetToken);
            if (accepted) localMusic().rememberVolume();
            return accepted;
        }
        synchronized (lifecycle) {
            Session active = session;
            if (active == null || !active.active()) return false;
            Process connection = active.process;
            if (connection == null || !connection.isAlive()) return false;
            MediaVolumeCommand command = MediaVolumeCommand.create(snapshot, expectedTargetToken, ++nextVolumeRequest, volume);
            if (command == null) return false;
            active.commands.removeIf(queued -> queued.kind() == CommandKind.VOLUME);
            long now = System.nanoTime();
            if (!active.commands.offer(new Command(command.encode(), now, connection, CommandKind.VOLUME, command.targetToken())))
                return false;
            pendingVolume.queued(command, now);
            snapshot = snapshot.withVolume(command.volume());
            return true;
        }
    }

    /** Repeated +/-10 s presses accumulate until the player reports the prior seek's actual position. */
    public long seekBy(long deltaMs) {
        if (localSelected()) {
            MediaSnapshot sample = snapshot();
            return seekTo(Math.max(0, sample.playbackPosition() + Math.clamp(deltaMs, -31_536_000_000L, 31_536_000_000L)), sample.trackToken());
        }
        synchronized (lifecycle) {
            MediaSnapshot sample = snapshot;
            long base = pendingSeek.base(sample, System.nanoTime());
            // Input is intentionally bounded before addition; controls cannot overflow a timeline.
            long target = Math.clamp(base, 0, 31_536_000_000L)
                    + Math.clamp(deltaMs, -31_536_000_000L, 31_536_000_000L);
            return seekTo(target, sample.trackToken());
        }
    }

    private boolean offer(String command) {
        if (!controlsAllowed || closed) return false;
        synchronized (lifecycle) {
            Session active = session;
            if (active != null && active.active() && snapshot.available()) {
                Process process = active.process;
                if (process != null && process.isAlive()) {
                    String token = platform == MediaBridgePlatform.LINUX ? snapshot.volumeTargetToken() : snapshot.trackToken();
                    String wire = "transport:" + token + ":" + command;
                    return active.commands.offer(new Command(wire, System.nanoTime(), process, CommandKind.TRANSPORT, token));
                }
            }
            return false;
        }
    }

    private final class Session {
        private final AtomicBoolean stopped = new AtomicBoolean();
        private final ArrayBlockingQueue<Command> commands = new ArrayBlockingQueue<>(16);
        private final MediaProtocol protocol;
        private final String selectedSource = preferredSource;
        private final Thread worker;
        private final CountDownLatch finished = new CountDownLatch(1);
        private Session predecessor;
        private volatile Process process;
        private volatile long lastPacketNanos;

        Session(long initialRevision, Session previous) {
            protocol = new MediaProtocol(initialRevision);
            predecessor = previous;
            worker = daemon("bloodhelper-media", this::run);
        }
        boolean active() { return !stopped.get() && !closed && enabled && session == this; }

        void publish(MediaSnapshot observation) {
            synchronized (lifecycle) {
                if (!active()) return;
                sources = protocol.sources();
                snapshot = pendingVolume.reconcile(observation, System.nanoTime());
                pendingSeek.base(observation, System.nanoTime());
                pendingFavorite.active(observation, System.nanoTime());
                status = observation.available() ? observation.playing() ? "playing" : "paused"
                        : protocol.diagnostic().isEmpty() ? "no_session" : "unavailable";
            }
        }
        void setStatus(String value) {
            synchronized (lifecycle) { if (active()) status = value; }
        }
        void diagnose(String value) {
            synchronized (lifecycle) { if (active()) diagnostic = safeMessage(value); }
        }

        void run() {
            Path directory = null;
            try {
                // Rapid module off/on must not let a new bridge capture its predecessor's
                // temporary ducked level as a baseline. Only this background worker waits.
                if (predecessor != null) {
                    while (active() && !predecessor.finished.await(100, TimeUnit.MILLISECONDS)) { }
                    predecessor = null;
                }
                if (!active()) return;
                Path parent = Path.of(System.getProperty("java.io.tmpdir"), "bloodhelper");
                Files.createDirectories(parent);
                directory = Files.createTempDirectory(parent, "media-");
                for (String resource : platform.resources()) {
                    try (InputStream embedded = MediaService.class.getResourceAsStream("/bloodhelper/" + resource)) {
                        if (embedded == null) throw new IOException("Bundled media resource is missing");
                        Files.copy(embedded, directory.resolve(resource));
                    }
                }
                var arguments = platform.arguments(directory, selectedSource);
                int failures = 0;
                while (active()) {
                    long connectedAt = System.nanoTime();
                    Process connection = null;
                    try {
                        setStatus("starting");
                        connection = new ProcessBuilder(arguments).start();
                        process = connection;
                        // Disabling during ProcessBuilder.start must never revive a stopped session.
                        if (!active()) break;
                        lastPacketNanos = System.nanoTime();
                        Process bridge = connection;
                        daemon("bloodhelper-media-controls", () -> writeCommands(bridge)).start();
                        daemon("bloodhelper-media-diagnostics", () -> drainErrors(bridge)).start();
                        daemon("bloodhelper-media-watchdog", () -> watch(bridge)).start();
                        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                            String line;
                            while (active() && (line = MediaProtocol.readLine(reader)) != null) {
                                if (line.isBlank()) continue;
                                MediaSnapshot observation = protocol.accept(line);
                                lastPacketNanos = System.nanoTime();
                                publish(observation);
                                diagnose(protocol.diagnostic());
                            }
                        }
                    } catch (IOException | RuntimeException failure) {
                        diagnose(failure.getClass().getSimpleName() + ": " + failure.getMessage());
                    } finally {
                        if (connection != null) finishConnection(connection);
                        process = null;
                        commands.clear();
                        publish(protocol.clear());
                    }
                    if (active()) {
                        setStatus("unavailable");
                        if (System.nanoTime() - connectedAt > TimeUnit.SECONDS.toNanos(30)) failures = 0;
                        long retryMs = Math.min(30_000, 1_000L << Math.min(5, failures++));
                        Thread.sleep(retryMs);
                    }
                }
            } catch (IOException | RuntimeException failure) {
                diagnose(failure.getClass().getSimpleName() + ": " + failure.getMessage());
                setStatus("unavailable");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                if (directory != null) {
                    try {
                        for (String resource : platform.resources()) Files.deleteIfExists(directory.resolve(resource));
                        Files.deleteIfExists(directory);
                    } catch (IOException ignored) {
                        // External VM termination can leave a harmless script in the OS temp folder.
                    }
                }
                predecessor = null;
                finished.countDown();
            }
        }

        void writeCommands(Process connection) {
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(connection.getOutputStream(), StandardCharsets.UTF_8))) {
                long lastVolumeNanos = 0;
                long lastDuckingNanos = 0;
                MediaDuckingIntent sentDucking = null;
                while (active() && connection.isAlive() && process == connection) {
                    MediaDuckingIntent desired = ducking;
                    long now = System.nanoTime();
                    if (desired.active() && now - duckingUpdatedNanos > TimeUnit.SECONDS.toNanos(3))
                        desired = new MediaDuckingIntent(desired.epoch(), false, desired.remainingThousandths());
                    if (!desired.equals(sentDucking) || desired.active()
                            && now - lastDuckingNanos >= TimeUnit.SECONDS.toNanos(1)) {
                        writer.write(desired.encode());
                        writer.newLine();
                        writer.flush();
                        sentDucking = desired;
                        lastDuckingNanos = now;
                    }
                    Command command = commands.poll(100, TimeUnit.MILLISECONDS);
                    if (command == null || command.connection() != connection || !active() || process != connection
                            || System.nanoTime() - command.createdNanos() > TimeUnit.SECONDS.toNanos(2)) {
                        rejectUnsentFavorite(command); continue;
                    }
                    if (command.kind() == CommandKind.VOLUME) {
                        // Coalesce a drag independently of seek and transport commands; at most 20 writes/s.
                        long wait = TimeUnit.MILLISECONDS.toNanos(50) - (System.nanoTime() - lastVolumeNanos);
                        if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                        for (Command queued : commands) {
                            if (queued.kind() == CommandKind.VOLUME && queued.connection() == connection
                                    && queued.createdNanos() >= command.createdNanos() && commands.remove(queued)) command = queued;
                        }
                    }
                    MediaSnapshot observed = snapshot;
                    if (!controlsAllowed || !active() || process != connection) { rejectUnsentFavorite(command); continue; }
                    if (command.kind() == CommandKind.TRANSPORT && !command.token().equals(
                            platform == MediaBridgePlatform.LINUX ? observed.volumeTargetToken() : observed.trackToken())) continue;
                    if (command.kind() == CommandKind.SEEK && (!observed.canSeek()
                            || !command.token().equals(observed.trackToken()))) continue;
                    if (command.kind() == CommandKind.FAVORITE && (!observed.favorite().canAdd()
                            || !command.token().equals(observed.trackToken()))) {
                        rejectUnsentFavorite(command); continue;
                    }
                    if (command.kind() == CommandKind.VOLUME && (!observed.canControlVolume()
                            || !command.token().equals(observed.volumeTargetToken()))) continue;
                    writer.write(command.name());
                    writer.newLine();
                    writer.flush();
                    if (command.kind() == CommandKind.VOLUME) lastVolumeNanos = System.nanoTime();
                }
            } catch (IOException ignored) {
                // The reader reconnects; old commands never cross a connection or module toggle.
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        void watch(Process connection) {
            try {
                while (active() && connection.isAlive() && process == connection) {
                    Thread.sleep(1_000);
                    if (System.nanoTime() - lastPacketNanos > STALE_NANOS) {
                        diagnose("Media bridge timed out");
                        finishConnection(connection);
                        return;
                    }
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        void drainErrors(Process connection) {
            try (InputStreamReader reader = new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8)) {
                char[] buffer = new char[1024];
                int count;
                while ((count = reader.read(buffer)) >= 0) {
                    if (count > 0 && process == connection) diagnose(new String(buffer, 0, count));
                }
            } catch (IOException ignored) { }
        }
        void stop() {
            stopped.set(true);
            commands.clear();
            Process bridge = process;
            // EOF reaches the bridge's finally block, restoring only its untouched baselines.
            // Never wait for native audio or process shutdown on Minecraft's render/tick thread.
            if (bridge != null) daemon("bloodhelper-media-stop", () -> finishConnection(bridge)).start();
            else worker.interrupt();
        }
    }

    private void rejectUnsentFavorite(Command command) {
        if (command == null || command.kind() != CommandKind.FAVORITE) return;
        synchronized (lifecycle) { pendingFavorite.rejected(command.name()); }
    }

    private void finishConnection(Process bridge) {
        try { bridge.getOutputStream().close(); } catch (IOException ignored) { }
        try {
            // Linux discovery + guarded restoration may need several bounded D-Bus calls.
            // This method is only called on background workers, never the render thread.
            if (!bridge.waitFor(platform == MediaBridgePlatform.LINUX ? 8 : 3, TimeUnit.SECONDS)) bridge.destroyForcibly();
        } catch (InterruptedException interrupted) {
            bridge.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    private static MediaSnapshot emptyAfter(MediaSnapshot previous) {
        return new MediaSnapshot("", "", 0, 0, false, null, previous.revision() + 1);
    }
    private static String safeMessage(String message) {
        String clean = message.replaceAll("[\\p{Cntrl}]", " ");
        return clean.substring(0, Math.min(512, clean.length()));
    }
    private static Thread daemon(String name, Runnable action) {
        Thread thread = new Thread(action, name);
        thread.setDaemon(true);
        return thread;
    }

    /** Final shutdown; subsequent start/setEnabled calls are ignored. */
    @Override
    public void close() {
        if (localMusic != null) localMusic.close();
        Session previous;
        synchronized (lifecycle) {
            if (closed) return;
            closed = true;
            enabled = false;
            previous = session;
            session = null;
            sources = MediaSources.empty();
            snapshot = emptyAfter(snapshot);
            pendingSeek.clear(); pendingVolume.clear(); pendingFavorite.clear();
            ducking = new MediaDuckingIntent(ducking.epoch(), false, ducking.remainingThousandths());
            duckingContext = null;
            status = supported ? "stopped" : "unsupported_os";
        }
        if (previous != null) previous.stop();
    }
    private enum CommandKind { TRANSPORT, SEEK, VOLUME, FAVORITE }
    private record Command(String name, long createdNanos, Process connection, CommandKind kind, String token) {}
}
