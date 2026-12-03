package ru.bloodhelper.client.music;

/** Retains a frozen, non-interactive visual across brief empty GSMTC observations between songs. */
public final class MediaDisplayTransition {
    private static final long GRACE_NANOS = 800_000_000L;
    private MediaSnapshot last, frozen;
    private long lastAvailable;
    private boolean holding;

    public MediaSnapshot observe(MediaSnapshot sample, long now) {
        if (sample.available()) {
            last = sample; lastAvailable = now; frozen = null; holding = false;
            return sample;
        }
        long gap = now - lastAvailable;
        if (last == null || gap < 0 || gap >= GRACE_NANOS) { clear(); return sample; }
        if (frozen == null) {
            // Artwork is copied only once per transition, never every render frame.
            frozen = new MediaSnapshot(last.title(), last.artist(), last.playbackPosition(now), last.durationMs(),
                    last.playing(), last.artwork(), last.revision(), false, last.trackToken(), 0, false,
                    0, now, false, 0, "", 0, false, MediaFavoriteState.unavailable());
        }
        holding = true;
        return frozen;
    }
    public boolean holding() { return holding; }
    public void clear() { last = null; frozen = null; lastAvailable = 0; holding = false; }
}
