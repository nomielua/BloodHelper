package ru.bloodhelper.client.music;

import java.util.concurrent.TimeUnit;

/** Latest user intent until its own ACK; old ACKs cannot undo a newer drag position. */
final class PendingMediaVolume {
    private MediaVolumeCommand pending;
    private long queuedNanos;

    void queued(MediaVolumeCommand command, long nowNanos) {
        pending = command;
        queuedNanos = nowNanos;
    }

    MediaSnapshot reconcile(MediaSnapshot observed, long nowNanos) {
        if (pending == null) return observed;
        long elapsed = nowNanos - queuedNanos;
        if (!observed.canControlVolume() || !pending.targetToken().equals(observed.volumeTargetToken())
                || elapsed < 0 || elapsed >= TimeUnit.SECONDS.toNanos(2)
                || observed.volumeRequestId() >= pending.requestId()) {
            clear();
            return observed;
        }
        return observed.withVolume(pending.volume());
    }

    void clear() { pending = null; }
}
