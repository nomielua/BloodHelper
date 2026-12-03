package ru.bloodhelper.client.visuals;

/** GPU-independent timing and invalidation policy for temporal accumulation. */
public final class MotionBlurHistory {
    private Object world, camera, perspective, settings;
    private int width, height;
    private long previousNanos;
    private double x, y, z, strength, duration;
    private boolean valid;

    /** Zero means seed from this frame; no old image may be sampled. */
    public double advance(long now, Object world, Object camera, Object perspective, Object settings,
                          int width, int height, double x, double y, double z,
                          double strength, double durationMs) {
        long elapsed = now - previousNanos;
        double dx = x - this.x, dy = y - this.y, dz = z - this.z;
        boolean fresh = valid && this.world == world && this.camera == camera
                && this.perspective == perspective && this.settings == settings
                && this.width == width && this.height == height
                && this.strength == strength && this.duration == durationMs
                && elapsed > 0 && elapsed <= 250_000_000L
                && dx * dx + dy * dy + dz * dz <= 64;
        this.world = world; this.camera = camera; this.perspective = perspective; this.settings = settings;
        this.width = width; this.height = height; this.x = x; this.y = y; this.z = z;
        this.strength = strength; this.duration = durationMs; previousNanos = now;
        valid = world != null && camera != null && width > 1 && height > 1
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        return fresh && valid ? weight(elapsed / 1_000_000.0, strength, durationMs) : 0;
    }

    /** Exponential decay composes identically for one long or several short frames. */
    public static double weight(double elapsedMs, double strength, double durationMs) {
        if (!Double.isFinite(elapsedMs) || !Double.isFinite(strength) || !Double.isFinite(durationMs)
                || elapsedMs <= 0 || strength <= 0 || durationMs <= 0) return 0;
        return Math.exp(-elapsedMs / (Math.clamp(strength, 0, .9) * Math.clamp(durationMs, 20, 250)));
    }

    public void reset() { valid = false; world = camera = perspective = settings = null; previousNanos = 0; }
    public boolean valid() { return valid; }
}
