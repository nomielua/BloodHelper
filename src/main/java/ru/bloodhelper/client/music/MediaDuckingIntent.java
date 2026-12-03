package ru.bloodhelper.client.music;

/** Small immutable wire intent. Epochs prevent an old profile's baseline crossing into a new one. */
record MediaDuckingIntent(long epoch, boolean active, int remainingThousandths) {
    static MediaDuckingIntent create(long epoch, boolean active, double reductionPercent) {
        double reduction = Double.isFinite(reductionPercent) ? Math.clamp(reductionPercent, 0, 100) : 60;
        return new MediaDuckingIntent(Math.max(1, epoch), active,
                (int) Math.round((100 - reduction) * 10));
    }

    String encode() { return "duck:" + epoch + ":" + (active ? 1 : 0) + ":" + remainingThousandths; }
}
