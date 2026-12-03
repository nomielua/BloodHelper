package ru.bloodhelper.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small, texture-independent drawing primitives shared by the menu and HUD editor. */
public final class UiDraw {
    private UiDraw() {}

    public static int alpha(int rgb, int opacity) {
        return (Math.clamp(opacity, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static int blend(int first, int second, double amount) {
        double t = Math.clamp(amount, 0, 1);
        int r = (int) (((first >> 16) & 255) * (1 - t) + ((second >> 16) & 255) * t);
        int g = (int) (((first >> 8) & 255) * (1 - t) + ((second >> 8) & 255) * t);
        int b = (int) ((first & 255) * (1 - t) + (second & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public static void rounded(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int radius, int color) {
        if(SimpleHud.active()){roundedSolid(graphics,x,y,w,h,0,color);return;}
        if (w >= 24 && h >= 18 && color >>> 24 >= 96
                && (ReGlassCompat.draw(graphics, x, y, w, h, radius, color)
                || EmbeddedReGlass.draw(graphics, x, y, w, h, radius, color))) return;
        roundedSolid(graphics, x, y, w, h, radius, color);
    }

    /** Composited tints and indicators must not sample a second sheet of glass. */
    public static void roundedSolid(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int radius, int color) {
        if (radius <= 0 || SimpleHud.active()) {
            if (w > 0 && h > 0 && color >>> 24 != 0) graphics.fill(x, y, x + w, y + h, color);
            return;
        }
        RoundedShape.draw(graphics, x, y, w, h, radius, color, false);
    }

    public static void border(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int radius, int fill, int border) {
        if (ReGlassCompat.installed() || EmbeddedReGlass.active()) {
            rounded(graphics, x, y, w, h, radius, fill);
            outline(graphics, x, y, w, h, radius, border);
        } else {
            rounded(graphics, x, y, w, h, radius, border);
            rounded(graphics, x + 1, y + 1, w - 2, h - 2, Math.max(0, radius - 1), fill);
        }
    }

    /** One-pixel outline without painting underneath a translucent interior. */
    public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color) {
        if(SimpleHud.active()) return;
        RoundedShape.draw(g, x, y, w, h, radius, color, true);
    }
}
