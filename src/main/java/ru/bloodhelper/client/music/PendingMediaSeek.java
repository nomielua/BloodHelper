package ru.bloodhelper.client.music;

import java.util.concurrent.TimeUnit;

/** Client-side seek target until Windows reports the corresponding timeline change.
 * Accessed only while holding MediaService's lifecycle lock. */
final class PendingMediaSeek {
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(2);
    private long requestId;
    private long positionMs;
    private long queuedAtNanos;
    private String trackToken = "";

    void queued(MediaSeekCommand command, long nowNanos) {
        requestId = command.requestId();
        positionMs = command.positionMs();
        queuedAtNanos = nowNanos;
        trackToken = command.trackToken();
    }

    long base(MediaSnapshot sample, long nowNanos) {
        long observedPosition = sample.playbackPosition(nowNanos);
        if (requestId == 0) return observedPosition;
        long elapsed = nowNanos - queuedAtNanos;
        boolean acknowledged = sample.seekRequestId() == requestId;
        boolean expired = elapsed < 0 || elapsed >= TIMEOUT_NANOS;
        boolean rejected = acknowledged && !sample.seekAccepted();
        // WinRT accepting a request does not itself confirm a changed player timeline.
        boolean arrived = MediaSeekConfirmation.arrived(sample, requestId, positionMs, elapsed);
        if (expired || rejected || !sample.canSeek() || !trackToken.equals(sample.trackToken()) || arrived) {
            clear();
            return observedPosition;
        }
        return positionMs;
    }

    void clear() {
        requestId = 0;
        trackToken = "";
    }
}
