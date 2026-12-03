package ru.bloodhelper.client.config;

/** Defaults adapted from Better Name Visibility by Hoetty (MIT). */
public final class NameVisibilitySettings {
    public boolean enabled = false;
    public int textColor = 0xFFFFFFFF;
    public int backgroundColor = 0xFF000000;
    public int textOpacity = 100;
    public int backgroundOpacity = 24;
    public boolean fullbright = true;
    public double distantScale = .2;
    public boolean unlimitedDistance = false;
    public boolean disableTeamColors = false;
    public void sanitize() {
        textColor |= 0xFF000000; backgroundColor |= 0xFF000000;
        textOpacity = Math.clamp(textOpacity, 10, 100);
        backgroundOpacity = Math.clamp(backgroundOpacity, 0, 100);
        distantScale = Double.isFinite(distantScale) ? Math.clamp(distantScale, 0, 1) : .2;
    }
    public int foreground() { return withOpacity(textColor, textOpacity); }
    public int background() { return withOpacity(backgroundColor, backgroundOpacity); }
    private static int withOpacity(int rgb, int percent) {
        return (rgb & 0xFFFFFF) | (Math.round(Math.clamp(percent, 0, 100) * 2.55f) << 24);
    }
    public static float scale(double distance, double exponent) {
        if (!Double.isFinite(distance) || !Double.isFinite(exponent) || exponent <= 0) return 1;
        return (float)Math.pow(Math.clamp(distance, 1, 1024), Math.clamp(exponent, 0, 1));
    }
}
