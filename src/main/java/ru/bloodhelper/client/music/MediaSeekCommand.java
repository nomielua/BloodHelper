package ru.bloodhelper.client.music;

/** Typed, bounded wire command. No player-supplied title is ever written to stdin. */
record MediaSeekCommand(String trackToken, long requestId, long positionMs) {
    static MediaSeekCommand create(MediaSnapshot media, String expectedTrack, long requestId, long positionMs) {
        if (!media.available() || !media.canSeek() || requestId <= 0
                || !media.trackToken().equals(expectedTrack)) return null;
        long target = Math.clamp(positionMs, 0, Math.min(media.durationMs(), 365L * 24 * 60 * 60 * 1000));
        return new MediaSeekCommand(media.trackToken(), requestId, target);
    }

    String encode() { return "seek:" + trackToken + ":" + requestId + ":" + positionMs; }
}
