package ru.bloodhelper.client.config;

/** Optional temporal world blur. HUD and screens are composed after this effect. */
public final class MotionBlurSettings {
    public boolean enabled = false;
    public double strength = .45;
    public double durationMs = 90;
    public boolean duringZoom = true;

    public void normalize() {
        strength = Math.clamp(Double.isFinite(strength) ? strength : .45, 0, .9);
        durationMs = Math.clamp(Double.isFinite(durationMs) ? durationMs : 90, 20, 250);
    }
}
