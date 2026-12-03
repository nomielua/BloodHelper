package ru.bloodhelper.client.config;

/** Camera projection ratio, independent of window size and GUI coordinates. */
public final class AspectRatioSettings {
    public boolean enabled = false;
    public String preset = "4:3";
    public double customWidth = 4;
    public double customHeight = 3;

    public void sanitize() {
        if (preset == null || !java.util.List.of("NATIVE", "4:3", "5:4", "16:9", "16:10", "21:9", "CUSTOM").contains(preset)) preset = "4:3";
        customWidth = finite(customWidth, 4);
        customHeight = finite(customHeight, 3);
    }
    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, 1, 64) : fallback;
    }
    public float ratio(float nativeRatio) {
        if (!enabled) return nativeRatio;
        return switch (preset == null ? "NATIVE" : preset) {
            case "4:3" -> 4f / 3; case "5:4" -> 5f / 4;
            case "16:9" -> 16f / 9; case "16:10" -> 16f / 10;
            case "21:9" -> 21f / 9;
            case "CUSTOM" -> (float)Math.clamp(finite(customWidth, 4) / finite(customHeight, 3), .25, 4);
            default -> nativeRatio;
        };
    }
}
