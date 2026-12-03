package ru.bloodhelper.client.discord;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import static ru.bloodhelper.client.discord.DiscordRpcSession.*;

/** A single lazy, bounded worker. Nothing is opened/loaded until an explicitly enabled valid request. */
final class DiscordPresenceService implements AutoCloseable {
    private final DiscordRpcSession session;
    private ScheduledExecutorService worker;
    private volatile Request desired = new Request(0, "", null, Status.OFF);
    private boolean stopped;

    DiscordPresenceService() { this(new DiscordRpcSession(LocalDiscordIpc::open, ProcessHandle.current().pid())); }
    DiscordPresenceService(DiscordRpcSession session) { this.session = session; }

    synchronized void update(DiscordPresence presence, Status inactive) {
        if (stopped) return;
        Request old = desired;
        String effectiveId = presence == null ? "" : DiscordRpcProtocol.APPLICATION_ID;
        // A disable/re-enable cannot erase the intervening privacy boundary.
        long generation = old.generation() + ((!old.applicationId().equals(effectiveId) || (old.presence() == null) != (presence == null)) ? 1 : 0);
        desired = new Request(generation, effectiveId, presence, inactive);
        if (worker == null && desired.active()) {
            worker = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "BLOODHELPER Discord IPC"); thread.setDaemon(true); return thread;
            });
            worker.scheduleWithFixedDelay(() -> session.step(() -> desired, System.nanoTime()), 0, 100, TimeUnit.MILLISECONDS);
        }
    }
    synchronized void disconnected() {
        if (stopped) return;
        desired = new Request(desired.generation() + 1, "", null, Status.NO_WORLD);
    }
    Status status() { Request request = desired; return request.active() ? session.status() : request.inactiveStatus(); }

    @Override public synchronized void close() {
        if (stopped) return;
        stopped = true;
        desired = new Request(desired.generation() + 1, "", null, Status.STOPPED);
        if (worker != null) {
            worker.execute(session::close);
            worker.shutdown(); // cancels periodic tasks; queued close still runs
            // Keep bounded cleanup alive if the game exits immediately; never wait on the render thread.
            Thread cleanup = new Thread(() -> {
                try { worker.awaitTermination(1500, TimeUnit.MILLISECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }, "BLOODHELPER Discord cleanup");
            cleanup.setDaemon(false); cleanup.start();
        }
    }
}
