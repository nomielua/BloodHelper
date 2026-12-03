package ru.bloodhelper.client.config;

/** Local visual settings, also included in portable display profiles. */
public final class CrosshairSettings {
    public boolean enabled = false;
    public String mode = "SIMPLE", preset = "PLUS", colorMode = "STATIC";
    public int size = 5, thickness = 1, gap = 3, dotSize = 1, outline = 1;
    public boolean dot = true, showInF5 = true;
    public double scale = 1, opacity = 1;
    public int color = 0xFFFFFFFF, enemyColor = 0xFFFF5555, friendlyColor = 0xFF55FF88, outlineColor = 0xFF08080B;
    public int gridSize = 31;
    public int[] pixels = new int[31];

    public void sanitize() {
        if (!java.util.Set.of("SIMPLE", "PRESET", "CUSTOM").contains(mode == null ? "" : mode)) mode = "SIMPLE";
        if (preset == null || !ru.bloodhelper.client.modules.CrosshairPattern.PRESETS.contains(preset)) preset = "PLUS";
        if (!java.util.Set.of("STATIC", "INVERT", "DYNAMIC", "CHROMA").contains(colorMode == null ? "" : colorMode)) colorMode = "STATIC";
        size = Math.clamp(size, 1, 12); thickness = Math.clamp(thickness, 1, 6);
        gap = Math.clamp(gap, 0, 10); dotSize = Math.clamp(dotSize, 1, 6); outline = Math.clamp(outline, 0, 3);
        scale = Double.isFinite(scale) ? Math.clamp(scale, .5, 4) : 1;
        opacity = Double.isFinite(opacity) ? Math.clamp(opacity, .05, 1) : 1;
        gridSize = Math.clamp(gridSize, 3, 31);
        if (pixels == null) pixels = new int[gridSize];
        if (pixels.length != gridSize) pixels = java.util.Arrays.copyOf(pixels, gridSize);
        int allowed = (int)((1L << gridSize) - 1);
        for (int i = 0; i < pixels.length; i++) pixels[i] &= allowed;
    }
}
