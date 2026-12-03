package ru.bloodhelper.client.music;

/** Recognizes the observed seek result, allowing playback that elapsed before its arrival. */
public final class MediaSeekConfirmation {
    private static final long POSITION_TOLERANCE_MS = 1500;

    private MediaSeekConfirmation() {}

    public static boolean arrived(MediaSnapshot sample, long requestId, long targetMs, long elapsedNanos) {
        if (requestId <= 0 || targetMs < 0 || elapsedNanos < 0 || !sample.canSeek()
                || sample.seekRequestId() != requestId || !sample.seekAccepted()) return false;
        double advance = sample.playing() ? elapsedNanos / 1_000_000.0 * sample.playbackRate() : 0;
        // Use the observed position, never playbackPosition(): extrapolating an old sample
        // can reach the target even though the player has not published its new timeline.
        double distance = (double) sample.positionMs() - targetMs;
        return distance >= -POSITION_TOLERANCE_MS && distance <= advance + POSITION_TOLERANCE_MS;
    }
}
