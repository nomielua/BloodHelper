package ru.bloodhelper.client.music;

/** App-session token and integer thousandths; never interpolate application names in commands. */
record MediaVolumeCommand(String targetToken, long requestId, int thousandths) {
    static MediaVolumeCommand create(MediaSnapshot media, String expectedTarget, long requestId, double volume) {
        if (!media.available() || !media.canControlVolume() || requestId <= 0 || !Double.isFinite(volume)
                || !media.volumeTargetToken().equals(expectedTarget)) return null;
        return new MediaVolumeCommand(expectedTarget, requestId, (int) Math.round(Math.clamp(volume, 0, 1) * 1000));
    }

    double volume() { return thousandths / 1000.0; }
    String encode() { return "volume:" + targetToken + ":" + requestId + ":" + thousandths; }
}
