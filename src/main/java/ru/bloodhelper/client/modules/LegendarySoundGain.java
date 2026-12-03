package ru.bloodhelper.client.modules;

/** Attenuation only: malformed configuration defaults to vanilla, never to amplification. */
public final class LegendarySoundGain {
    private LegendarySoundGain() {}

    public static double bounded(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0, 1) : 1;
    }

    public static float multiplier(boolean enabled, double overall, double ability) {
        return enabled ? (float) (bounded(overall) * bounded(ability)) : 1;
    }

    /** Vanilla has already clamped the sound base and applied the category/master sliders. */
    public static float apply(float vanillaGain, float multiplier) {
        if (multiplier >= 1) return vanillaGain;
        return multiplier <= 0 ? 0 : vanillaGain * multiplier;
    }
}
