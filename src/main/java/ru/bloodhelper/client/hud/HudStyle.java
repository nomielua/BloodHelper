package ru.bloodhelper.client.hud;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.HudEditorScreen;
import ru.bloodhelper.client.gui.LiquidGlass;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.RenderQuality;

/** Shared HUD typography and surfaces. All measurements use the same scale as drawing. */
public final class HudStyle {
    public static final int TEXT = 0xFFF1F1F3;
    public static final int MUTED = 0xFFB6B7BF;
    public static final int FAINT = 0xFF898B96;
    public static final int TRACK = 0xFF2A2C31;
    public static final int BAR = 0xFF969AA4;
    private static final float TEXT_SCALE = 9f;
    private static final float LABEL_SCALE = 8f;
    private static final HudMotion motion = new HudMotion();

    private static boolean widgetSurface;
    static void beginWidget(){widgetSurface=false;}
    private HudStyle() {}

    public static void text(GuiGraphicsExtractor g, String value, int x, int y, int color, boolean shadow) {
        draw(g, CustomFont.regular(), value, x, y, TEXT_SCALE, color, shadow);
    }
    public static void text(GuiGraphicsExtractor g, String value, int x, int y, float size, int color, boolean shadow) {
        draw(g, CustomFont.regular(), value, x, y, size, color, shadow);
    }
    public static void strong(GuiGraphicsExtractor g, String value, int x, int y, int color, boolean shadow) {
        draw(g, CustomFont.medium(), value, x, y, TEXT_SCALE, color, shadow);
    }
    public static void label(GuiGraphicsExtractor g, String value, int x, int y, int color, boolean shadow) {
        draw(g, CustomFont.regular(), value, x, y, LABEL_SCALE, color, shadow);
    }
    public static int width(String value) { return measured(CustomFont.regular(), value, TEXT_SCALE); }
    public static int strongWidth(String value) { return measured(CustomFont.medium(), value, TEXT_SCALE); }
    public static int labelWidth(String value) { return measured(CustomFont.regular(), value, LABEL_SCALE); }
    public static String fit(String value, int maxWidth) { return fitted(CustomFont.regular(), value, maxWidth, TEXT_SCALE); }
    public static String fitStrong(String value, int maxWidth) { return fitted(CustomFont.medium(), value, maxWidth, TEXT_SCALE); }
    public static String fitLabel(String value, int maxWidth) { return fitted(CustomFont.regular(), value, maxWidth, LABEL_SCALE); }

    public static void panel(GuiGraphicsExtractor g, int width, int height, ClientConfig config) {
        surface(g, 0, 0, width, height, 4, config);
    }
    public static void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int radius, ClientConfig config) {
        surface(g, x, y, width, height, radius, config, 1);
    }
    public static void surface(GuiGraphicsExtractor g, int x, int y, int width, int height, int radius,
                               ClientConfig config, double visibility) {
        if (!config.background || !config.hudDetails) return;
        int opacity = (int)(Math.clamp(config.backgroundAlpha, 0, 255) * Math.clamp(visibility, 0, 1));
        if (opacity == 0 || config.simpleHud) return;
        widgetSurface=true;
        if (config.simpleHud) return;
        boolean glass = "LIQUID_GLASS".equals(config.surfaceStyle);
        int corner = glass ? Math.min(Math.max(radius, 8), Math.min(width, height) / 2) : radius;
        if (glass && RenderQuality.shadows()) {
            // A small contact shadow separates the glass edge from a bright world.
            // It follows visibility, so disappearing notifications leave no residue.
            UiDraw.rounded(g, x, y + 1, width, height, corner, UiDraw.alpha(0, opacity / 14));
        }
        LiquidGlass.surface(g, x, y, width, height, corner, UiDraw.alpha(ThemeColors.surface(config.backgroundColor, config.accent, ThemeColors.light()), opacity), config);
    }
    public static void separator(GuiGraphicsExtractor g, int x, int y, int height) {
        if (BloodHelperClient.config().simpleHud) return;
        g.fill(x, y + height / 4, x + 1, y + height - height / 4, ThemeColors.surface(0x354F525A));
    }
    public static void divider(GuiGraphicsExtractor g, int x, int y, int width) {
        if (BloodHelperClient.config().simpleHud) return;
        g.fill(x, y, x + width, y + 1, ThemeColors.surface(0x304F525A));
    }
    public static void resetMotion() { motion.reset(); }
    public static void progress(GuiGraphicsExtractor g, String key, int x, int y, int width, float progress, int color) {
        float target = Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0;
        boolean animate = !BloodHelperClient.config().simpleHud && BloodHelperClient.config().animations
                && !(Minecraft.getInstance().gui.screen() instanceof HudEditorScreen);
        float amount = (float)motion.value(key, target, System.nanoTime(), animate, RenderQuality.animationMillis(140));
        progress(g, x, y, width, amount, color);
    }
    public static void progress(GuiGraphicsExtractor g, int x, int y, int width, float progress, int color) {
        progress(g, x, y, width, progress, color, 1);
    }
    public static void progress(GuiGraphicsExtractor g, int x, int y, int width, float progress, int color, double visibility) {
        if (width <= 0) return;
        int opacity = (int)(255 * Math.clamp(visibility, 0, 1));
        UiDraw.rounded(g, x, y, width, 2, 1, UiDraw.alpha(ThemeColors.surface(TRACK), opacity));
        float amount = Float.isFinite(progress) ? Math.clamp(progress, 0, 1) : 0;
        int filled = Math.round(width * amount);
        if (filled > 0) UiDraw.rounded(g, x, y, filled, 2, 1, UiDraw.alpha(ThemeColors.icon(color), opacity));
    }
    public static String tr(String ru, String en) {
        return tr(BloodHelperClient.config(), ru, en);
    }
    public static String tr(ClientConfig config, String ru, String en) {
        return "ru".equals(config.language) ? ru : en;
    }
    private static void draw(GuiGraphicsExtractor g, CustomFont font, String value, int x, int y, float size,
                             int color, boolean shadow) {
        if (value == null || value.isEmpty()) return;
        var cfg = BloodHelperClient.config();
        if (!cfg.simpleHud && cfg.hudAutoReadability && (!"LIQUID_GLASS".equals(cfg.surfaceStyle) || !widgetSurface || !cfg.background || !cfg.hudDetails)) {
            int backing = ThemeColors.light() ? 0xD8FFFFFF : 0xC0000000;
            UiDraw.rounded(g, x - 1, y - 1, (int)Math.ceil(font.width(value,size)) + 2, (int)Math.ceil(size) + 3, 2,
                    UiDraw.alpha(backing, (backing >>> 24) * (color >>> 24) / 255));
        }
        if (shadow && BloodHelperClient.config().textShadow && (cfg.simpleHud || RenderQuality.shadows()))
            font.drawRaw(g, value, x + .5f, y + .5f, size, UiDraw.alpha(0, (color >>> 24) / 2));
        font.draw(g, value, x, y, size, color);
    }
    private static int measured(CustomFont font, String value, float size) {
        return value == null ? 0 : (int)Math.ceil(font.width(value, size));
    }
    private static String fitted(CustomFont font, String value, int maxWidth, float size) {
        return font.ellipsize(value, size, maxWidth);
    }
}
