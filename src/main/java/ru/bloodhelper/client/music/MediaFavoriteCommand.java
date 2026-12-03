package ru.bloodhelper.client.music;

/** Idempotent add request, bound to the exact observation displayed by the HUD. */
record MediaFavoriteCommand(String trackToken, long requestId) {
    static MediaFavoriteCommand create(MediaSnapshot snapshot, String expectedTrack, long requestId) {
        if (snapshot == null || !snapshot.available() || !snapshot.favorite().canAdd() || requestId <= 0
                || !snapshot.trackToken().matches("[a-f0-9]{32}")
                || !snapshot.trackToken().equals(expectedTrack)) return null;
        return new MediaFavoriteCommand(expectedTrack, requestId);
    }

    String encode() { return "favorite:" + trackToken + ":" + requestId; }
}
