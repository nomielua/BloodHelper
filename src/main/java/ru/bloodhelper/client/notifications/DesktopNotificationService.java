package ru.bloodhelper.client.notifications;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** A bounded, lazy worker. Tick/render paths never call Windows, spawn processes or wait. */
public final class DesktopNotificationService implements AutoCloseable {
    interface Backend {
        boolean supported();
        boolean foreground(long window);
        boolean show(long window, DesktopNotification notification);
        void clear();
    }
    private record Context(boolean enabled, boolean focused, long session, long window) {}
    private final Backend backend;
    private final ThreadPoolExecutor worker;
    private volatile Context context = new Context(false, true, 0, 0);
    private volatile String status;
    private volatile boolean closed;
    private volatile boolean activated;

    public DesktopNotificationService() { this(new WindowsNotificationBackend()); }
    DesktopNotificationService(Backend backend) {
        this.backend = backend;
        status = backend.supported() ? "windows" : "unsupported";
        worker = new ThreadPoolExecutor(0, 1, 20, TimeUnit.SECONDS, new ArrayBlockingQueue<>(4), runnable -> {
            Thread thread = new Thread(runnable, "bloodhelper-desktop-alerts");
            thread.setDaemon(true); return thread;
        }, new ThreadPoolExecutor.DiscardPolicy());
    }

    public boolean supported() { return backend.supported(); }
    public String status() { return status; }

    public void context(boolean enabled, boolean focused, long session, long window) {
        Context previous = context;
        if (previous.enabled == enabled && previous.focused == focused && previous.session == session
                && previous.window == window) return;
        context = new Context(enabled, focused, session, window);
        if (closed || !supported()) return;
        if (!enabled || focused || previous.session != session || previous.window != window) {
            worker.getQueue().clear();
            // No worker is started while the module has never submitted a notification.
            if (activated) worker.execute(this::clearQuietly);
        }
    }

    public void submit(DesktopNotification notification) {
        Context submitted = context;
        if (closed || !supported() || !allowed(submitted)) return;
        activated = true;
        worker.execute(() -> {
            // Identity rejects even a focus-away/focus-back race in the same session.
            if (closed || context != submitted || !allowed(submitted)) return;
            try {
                if (backend.foreground(submitted.window)) return;
                if (context != submitted || closed) return;
                status = backend.show(submitted.window, notification) ? "submitted" : "unavailable";
                if (context != submitted || closed) clearQuietly();
            } catch (RuntimeException | LinkageError failure) { status = "unavailable"; clearQuietly(); }
        });
    }

    private static boolean allowed(Context context) { return context.enabled && !context.focused && context.window != 0; }
    private void clearQuietly() {
        try { backend.clear(); } catch (RuntimeException | LinkageError ignored) { }
    }
    @Override public void close() {
        if (closed) return;
        closed = true;
        worker.getQueue().clear();
        if (activated) worker.execute(this::clearQuietly);
        worker.shutdown();
    }
}
