package ru.bloodhelper.client.config;

/** Local tooltip only; no packets, inventory changes or background scanning. */
public final class ShulkerPreviewSettings {
    public boolean enabled = false;
    public double scale = 1;

    public void sanitize() { scale = boundedScale(scale); }

    public static double boundedScale(double value) {
        return Double.isFinite(value) ? Math.clamp(value, .5, 2) : 1;
    }
}
