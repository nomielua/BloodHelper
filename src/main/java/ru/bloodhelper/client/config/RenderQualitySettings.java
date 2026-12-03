package ru.bloodhelper.client.config;

/** Presentation cost only: never changes Minecraft graphics, view distance or frame limits. */
public final class RenderQualitySettings {
    public String glassQuality = "BALANCED";
    public boolean shadows = true;
    public double animationSpeed = 1.0;
    public boolean diagnostics = false;

    public void sanitize() {
        if (!"LOW".equals(glassQuality) && !"BALANCED".equals(glassQuality) && !"HIGH".equals(glassQuality))
            glassQuality = "BALANCED";
        animationSpeed = Double.isFinite(animationSpeed) ? Math.clamp(animationSpeed, .5, 2) : 1;
    }

    /** A half-size image has four times as many pixels as a quarter-size one. */
    public int blurMipLevel() { return "HIGH".equals(glassQuality) ? 1 : 2; }
    public int blurTaps() { return "LOW".equals(glassQuality) ? 5 : 9; }
    public boolean dispersion() { return !"LOW".equals(glassQuality); }
    public double animationMillis(double normalMillis) {
        double speed = Double.isFinite(animationSpeed) ? Math.clamp(animationSpeed, .5, 2) : 1;
        return normalMillis / speed;
    }
    public int blurWidth(int width) { return Math.max(1, width >> blurMipLevel()); }
    public int blurHeight(int height) { return Math.max(1, height >> blurMipLevel()); }
    public long blurPixels(int width, int height, double blur) {
        return Double.isFinite(blur) && blur > 0 ? 2L * blurWidth(width) * blurHeight(height) : 0;
    }
}
