package ru.bloodhelper.client.music;

import java.io.IOException;
import javax.sound.sampled.*;

/** Bounded PCM streaming on a daemon. UI actions never decode files or wait for audio hardware. */
public final class LocalMusicPlayer implements AutoCloseable {
    private final Object lock = new Object();
    private volatile boolean closed, playing, ended;
    private volatile LocalMusicLibrary.Track track;
    private volatile MediaSnapshot snapshot = MediaSnapshot.empty();
    private volatile String status = "no_session", error = "";
    private volatile double volume = .7, ducking = 1;
    private long generation, targetMs, seekRequest, revision;
    private Thread worker;
    public MediaSnapshot snapshot() { return snapshot; }
    public String status() { return status; }
    public String error() { return error; }
    public String trackId() { var value = track; return value == null ? "" : value.id(); }
    public void play(LocalMusicLibrary.Track next, double initialVolume) {
        synchronized (lock) {
            if (closed) return;
            track = next; volume = Math.clamp(initialVolume, 0, 1); playing = true; ended = false;
            targetMs = 0; seekRequest = 0; generation++; error = ""; status = "starting";
            snapshot = MediaSnapshot.empty();
            if (worker == null) { worker = new Thread(this::run, "bloodhelper-local-audio"); worker.setDaemon(true); worker.start(); }
            lock.notifyAll();
        }
    }
    public void toggle() { synchronized (lock) { if (track != null && !closed) {
        if (ended || "unavailable".equals(status)) { targetMs = 0; generation++; ended = false; }
        playing = !playing; lock.notifyAll();
    } } }
    public void stop() {
        synchronized (lock) { track = null; playing = false; generation++; snapshot = MediaSnapshot.empty(); status = "no_session"; lock.notifyAll(); }
    }
    public long seek(long millis, String expected) {
        synchronized (lock) {
            if (closed || track == null || !track.id().equals(expected) || !snapshot.canSeek()) return 0;
            targetMs = Math.clamp(millis, 0, Math.max(0, snapshot.durationMs() - 1)); ended = false; generation++; lock.notifyAll(); return ++seekRequest;
        }
    }
    public boolean volume(double value, String expected) {
        synchronized (lock) {
            if (closed || track == null || !track.id().equals(expected) || !Double.isFinite(value)) return false;
            volume = Math.clamp(value, 0, 1); snapshot = snapshot.withVolume(volume); return true;
        }
    }
    public void ducking(double factor) { ducking = Double.isFinite(factor) ? Math.clamp(factor, 0, 1) : 1; }
    public void refresh(LocalMusicLibrary.Track updated) {
        synchronized (lock) { if (track != null && updated != null && updated.id().equals(track.id())) track = updated; }
    }
    private void run() {
        long observed = -1;
        while (!closed) {
            LocalMusicLibrary.Track selected; long token, offset, request;
            synchronized (lock) {
                try { while (!closed && (track == null || generation == observed)) lock.wait(); }
                catch (InterruptedException interrupted) { if (closed) break; }
                if (closed) break;
                selected = track; token = generation; observed = generation; offset = targetMs; request = seekRequest;
            }
            try { stream(selected, token, offset, request); }
            catch (Exception failure) {
                synchronized (lock) {
                    if (token != generation || closed) continue;
                    playing = false; status = "unavailable";
                    error = failure instanceof LineUnavailableException ? "Audio output is unavailable"
                            : failure instanceof UnsupportedAudioFileException ? "Unsupported or damaged audio file"
                            : "Could not read or play this file";
                    snapshot = MediaSnapshot.empty();
                }
            }
        }
    }
    private boolean current(long token) { synchronized (lock) { return !closed && generation == token && track != null; } }
    private void stream(LocalMusicLibrary.Track selected, long token, long offset, long request) throws Exception {
        if (!java.nio.file.Files.isRegularFile(selected.file())) throw new IOException("Missing file");
        LocalMusicLyrics.load(selected);
        AudioFileFormat metadata = AudioSystem.getAudioFileFormat(selected.file().toFile());
        try (AudioInputStream encoded = AudioSystem.getAudioInputStream(selected.file().toFile())) {
            AudioFormat source = encoded.getFormat();
            if (!Float.isFinite(source.getSampleRate()) || source.getSampleRate() < 8000 || source.getSampleRate() > 192000
                    || source.getChannels() < 1 || source.getChannels() > 2) throw new UnsupportedAudioFileException();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, source.getSampleRate(), 16,
                    source.getChannels(), source.getChannels() * 2, source.getSampleRate(), false);
            try (AudioInputStream decoded = decode(selected.file().toFile(), metadata, pcm, encoded)) {
                long duration = source.getEncoding().toString().startsWith("MPEG")
                        ? Mp3Duration.milliseconds(selected.file().toFile()) : durationMs(metadata, decoded);
                long framesToSkip = (long)(Math.max(0, offset) * pcm.getFrameRate() / 1000);
                long skipBytes = framesToSkip * pcm.getFrameSize(), skipped = 0;
                byte[] bytes = new byte[4096 - 4096 % pcm.getFrameSize()];
                while (skipped < skipBytes && current(token)) {
                    int read = decoded.read(bytes, 0, (int)Math.min(bytes.length, skipBytes - skipped));
                    if (read < 0) break; skipped += read;
                }
                if (!current(token)) return;
                long base = (long)(skipped / (double)pcm.getFrameSize() * 1000 / pcm.getFrameRate());
                SourceDataLine line = AudioSystem.getSourceDataLine(pcm);
                try {
                    line.open(pcm, Math.max(bytes.length, (int)(pcm.getFrameRate() / 10) * pcm.getFrameSize()));
                    line.start();
                    while (current(token)) {
                        if (!playing) {
                            line.stop(); publish(selected, token, base + line.getMicrosecondPosition() / 1000, duration, request, false);
                            synchronized (lock) { if (!playing && current(token)) lock.wait(50); }
                            continue;
                        }
                        if (!line.isRunning()) line.start();
                        int read = decoded.read(bytes, 0, bytes.length);
                        if (read < 0) {
                            // Buffer duration is bounded to 100 ms; keep cancellation responsive during drain.
                            while (current(token) && playing && line.available() < line.getBufferSize()) Thread.sleep(10);
                            if (!current(token)) return;
                            if (!playing) continue;
                            playing = false; ended = true; publish(selected, token, duration > 0 ? duration : base + line.getMicrosecondPosition() / 1000, duration, request, false);
                            return;
                        }
                        applyGain(bytes, read, volume * ducking);
                        int written = 0;
                        while (written < read && current(token)) written += line.write(bytes, written, read - written);
                        publish(selected, token, base + line.getMicrosecondPosition() / 1000, duration, request, true);
                    }
                } finally { line.stop(); line.flush(); line.close(); }
            }
        }
    }
    private void publish(LocalMusicLibrary.Track selected, long token, long position, long duration, long request, boolean active) {
        synchronized (lock) {
            if (!current(token)) return;
            LocalMusicLibrary.Track current = track;
            snapshot = new MediaSnapshot(current.title(), "Local music", position, duration, active, null, ++revision,
                    duration > 0, current.id(), request, request > 0, 1, System.nanoTime(), true, volume,
                    current.id(), 0, false, new MediaFavoriteState("local", true, current.favorite(), 0, false, current.favorite() ? "saved" : "ready"));
            status = active ? "playing" : "paused";
        }
    }
    static long durationMs(AudioFileFormat metadata, AudioInputStream decoded) {
        Object property = metadata.properties().get("duration");
        if (property instanceof Number number && number.longValue() > 0) return number.longValue() / 1000;
        return decoded.getFrameLength() > 0 && decoded.getFormat().getFrameRate() > 0
                ? (long)(decoded.getFrameLength() * 1000 / decoded.getFormat().getFrameRate()) : 0;
    }
    static AudioInputStream decode(java.io.File file, AudioFileFormat metadata, AudioFormat pcm, AudioInputStream encoded) throws IOException {
        if ("VORBISENC".equals(encoded.getFormat().getEncoding().toString())) {
            Object value = metadata.properties().get("duration");
            return VorbisPcmStream.open(file, value instanceof Number n ? n.longValue() / 1000 : 0);
        }
        return AudioSystem.getAudioInputStream(pcm, encoded);
    }
    static void applyGain(byte[] bytes, int count, double gain) {
        for (int i = 0; i + 1 < count; i += 2) {
            short value = (short)((bytes[i] & 255) | bytes[i + 1] << 8);
            int scaled = (int)Math.round(value * Math.clamp(gain, 0, 1));
            bytes[i] = (byte)scaled; bytes[i + 1] = (byte)(scaled >> 8);
        }
    }
    @Override public void close() { synchronized (lock) { closed = true; generation++; lock.notifyAll(); if (worker != null) worker.interrupt(); } }
}
