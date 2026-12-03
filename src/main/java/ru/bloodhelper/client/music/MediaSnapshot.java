package ru.bloodhelper.client.music;

/** One immutable Windows media observation. Position is in milliseconds, relative to track start. */
public record MediaSnapshot(String title, String artist, long positionMs, long durationMs,
                            boolean playing, byte[] artwork, long revision, boolean canSeek,
                            String trackToken, long seekRequestId, boolean seekAccepted,
                            double playbackRate, long observedAtNanos, boolean canControlVolume, double volume,
                            String volumeTargetToken, long volumeRequestId, boolean volumeAccepted,
                            MediaFavoriteState favorite) {
    public MediaSnapshot {
        title = title == null ? "" : title;
        artist = artist == null ? "" : artist;
        durationMs = Math.max(0, durationMs);
        positionMs = Math.max(0, positionMs);
        if (durationMs > 0) positionMs = Math.min(positionMs, durationMs);
        artwork = artwork == null ? null : artwork.clone();
        trackToken = trackToken == null ? "" : trackToken;
        canSeek = canSeek && (!title.isBlank() || !artist.isBlank()) && durationMs > 0 && trackToken.matches("[a-f0-9]{32}");
        seekRequestId = Math.max(0, seekRequestId);
        seekAccepted = seekAccepted && seekRequestId > 0;
        playbackRate = Double.isFinite(playbackRate) ? Math.clamp(playbackRate, 0, 16) : 1;
        volumeTargetToken = volumeTargetToken == null ? "" : volumeTargetToken;
        canControlVolume = canControlVolume && (!title.isBlank() || !artist.isBlank())
                && volumeTargetToken.matches("[a-f0-9]{32}") && Double.isFinite(volume);
        volume = Double.isFinite(volume) ? Math.clamp(volume, 0, 1) : 0;
        volumeRequestId = Math.max(0, volumeRequestId);
        volumeAccepted = volumeAccepted && volumeRequestId > 0;
        favorite = favorite == null || !trackToken.matches("[a-f0-9]{32}")
                || title.isBlank() ? MediaFavoriteState.unavailable() : favorite;
    }

    /** Compatibility with observations predating favorite controls. */
    public MediaSnapshot(String title, String artist, long positionMs, long durationMs,
                         boolean playing, byte[] artwork, long revision, boolean canSeek,
                         String trackToken, long seekRequestId, boolean seekAccepted,
                         double playbackRate, long observedAtNanos, boolean canControlVolume, double volume,
                         String volumeTargetToken, long volumeRequestId, boolean volumeAccepted) {
        this(title, artist, positionMs, durationMs, playing, artwork, revision, canSeek,
                trackToken, seekRequestId, seekAccepted, playbackRate, observedAtNanos,
                canControlVolume, volume, volumeTargetToken, volumeRequestId, volumeAccepted,
                MediaFavoriteState.unavailable());
    }

    /** Compatibility constructor for observations predating application volume control. */
    public MediaSnapshot(String title, String artist, long positionMs, long durationMs,
                         boolean playing, byte[] artwork, long revision, boolean canSeek,
                         String trackToken, long seekRequestId, boolean seekAccepted,
                         double playbackRate, long observedAtNanos) {
        this(title, artist, positionMs, durationMs, playing, artwork, revision, canSeek,
                trackToken, seekRequestId, seekAccepted, playbackRate, observedAtNanos,
                false, 0, "", 0, false);
    }

    MediaSnapshot withVolume(double target) {
        if (volume == target) return this;
        return new MediaSnapshot(title, artist, positionMs, durationMs, playing, artwork, revision,
                canSeek, trackToken, seekRequestId, seekAccepted, playbackRate, observedAtNanos,
                canControlVolume, target, volumeTargetToken, volumeRequestId, volumeAccepted, favorite);
    }
    MediaSnapshot withPlayback(long position, boolean isPlaying, long now) {
        return new MediaSnapshot(title, artist, position, durationMs, isPlaying, artwork, revision, canSeek,
                trackToken, seekRequestId, seekAccepted, playbackRate, now, canControlVolume, volume,
                volumeTargetToken, volumeRequestId, volumeAccepted, favorite);
    }

    /** Compatibility constructor for fixtures and callers without a timestamped observation. */
    public MediaSnapshot(String title, String artist, long positionMs, long durationMs,
                         boolean playing, byte[] artwork, long revision, boolean canSeek,
                         String trackToken, long seekRequestId, boolean seekAccepted) {
        this(title, artist, positionMs, durationMs, playing, artwork, revision, canSeek,
                trackToken, seekRequestId, seekAccepted, 1, System.nanoTime());
    }

    /** One clock shared by island, progress, keybinds and world lyrics, independent of when UI appears. */
    public long playbackPosition() { return playbackPosition(System.nanoTime()); }

    long playbackPosition(long nowNanos) {
        // Stop extrapolating a stale connection. Normally the bridge observes every 250 ms;
        // the watchdog independently clears a disconnected player.
        long elapsedMs = Math.clamp((nowNanos - observedAtNanos) / 1_000_000, 0, 1500);
        long advance = playing ? (long) (elapsedMs * playbackRate) : 0;
        long position = positionMs > Long.MAX_VALUE - advance ? Long.MAX_VALUE : positionMs + advance;
        return durationMs > 0 ? Math.min(position, durationMs) : position;
    }

    /** Non-interactive previews and older protocol observations have no seek capability. */
    public MediaSnapshot(String title, String artist, long positionMs, long durationMs,
                         boolean playing, byte[] artwork, long revision) {
        this(title, artist, positionMs, durationMs, playing, artwork, revision, false, "", 0, false);
    }

    /** Call only when revision changes: this accessor returns a defensive copy. */
    @Override
    public byte[] artwork() {
        return artwork == null ? null : artwork.clone();
    }

    public static MediaSnapshot empty() {
        return new MediaSnapshot("", "", 0, 0, false, null, 0);
    }

    public boolean available() {
        return !title.isBlank() || !artist.isBlank();
    }
}
