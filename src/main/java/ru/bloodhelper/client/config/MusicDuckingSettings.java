package ru.bloodhelper.client.config;

/** Attenuates only the selected music application's audio sessions during a confirmed PvP tag. */
public final class MusicDuckingSettings {
    public boolean enabled = false;
    /** Reduction relative to the volume before combat: 60% leaves 40% playing. */
    public double reductionPercent = 60.0;

    public void sanitize() {
        reductionPercent = Double.isFinite(reductionPercent)
                ? Math.clamp(reductionPercent, 0.0, 100.0) : 60.0;
    }
}
