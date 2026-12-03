package ru.bloodhelper.client.music;

/** Immediate transport feedback, reconciled with the player rather than reported as confirmed playback. */
final class PendingMediaPlayback {
    private String token = "";
    private boolean target;
    private long queuedAt, position;
    void toggle(MediaSnapshot current, long now) {
        var visible = view(current, now);
        token = current.trackToken(); target = !visible.playing();
        position = visible.playbackPosition(now); queuedAt = now;
    }
    MediaSnapshot view(MediaSnapshot current, long now) {
        if (token.isEmpty()) return current;
        long elapsed = now - queuedAt;
        if (!current.available() || !token.equals(current.trackToken()) || elapsed < 0 || elapsed > 1_500_000_000L
                || current.observedAtNanos() > queuedAt && current.playing() == target) {
            clear(); return current;
        }
        long advanced = target ? (long)(elapsed / 1_000_000.0 * current.playbackRate()) : 0;
        return current.withPlayback(position + advanced, target, now);
    }
    void clear() { token = ""; }
}
