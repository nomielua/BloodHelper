package ru.bloodhelper.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;

/** Two ordinary rounded shapes: a neutral translucent fill and one accent-pixel rim. */
public final class OutlineSurface {
    public record Colors(int fill, int rim) { }
    private OutlineSurface() { }

    public static Colors colors(int opacity, int accent, boolean light, boolean menu) {
        int alpha = Math.clamp(opacity, 0, 255);
        int fill = light ? 0xF4F6F9 : 0x11161D;
        int rim = ThemeColors.icon(accent | 0xFF000000, accent, light);
        return new Colors(UiDraw.alpha(fill, (int)Math.round(alpha * (menu ? .92 : light ? .80 : .68))),
                UiDraw.alpha(rim, alpha));
    }

    public static void draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius,
                            int opacity, ClientConfig config, boolean menu) {
        if (width <= 0 || height <= 0 || opacity <= 0) return;
        var colors = colors(opacity, config.accent, "LIGHT".equals(config.themeMode), menu);
        // Keep small HUD pills and circular quick menus in their existing bounds.
        UiDraw.rounded(graphics, x, y, width, height, radius, colors.fill());
        UiDraw.outline(graphics, x, y, width, height, radius, colors.rim());
    }
}
