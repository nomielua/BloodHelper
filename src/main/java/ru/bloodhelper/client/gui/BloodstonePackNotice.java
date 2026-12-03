package ru.bloodhelper.client.gui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.hud.HudMotion;

/** A one-time setup hint, independent of optional HUD notifications. Client thread only. */
public final class BloodstonePackNotice {
    private static final int WIDTH = 240;
    private static final int BODY_SIZE = 9, BODY_LINE_HEIGHT = 12;
    private static final int BUTTON_WIDTH = 72, BUTTON_HEIGHT = 20;
    private static final int BUTTON_X = (WIDTH - BUTTON_WIDTH) / 2, BUTTON_BOTTOM = 9;
    private static final int CLOSE_SIZE = 18, CLOSE_X = WIDTH - 27, CLOSE_Y = 8;
    private static final long VISIBLE_NANOS = 12_000_000_000L;
    private static final long TRANSITION_NANOS = 220_000_000L;
    private static final HudMotion.Value buttonHover = new HudMotion.Value();
    private static boolean initialized, enabled;
    private static long shownAt, hideAt;
    private static double panelX, panelY, panelScale = 1;
    private static int panelHeight;
    private static boolean interactive;
    private static Object languageToken;
    private static String language;
    private static String title = "", dismissLabel = "";
    private static List<String> instruction = List.of();

    private BloodstonePackNotice() {}

    /** Loading an already enabled profile at startup never announces the setup again. */
    public static void initialize(boolean moduleEnabled) {
        initialized = true;
        enabled = moduleEnabled;
        shownAt = hideAt = 0;
        interactive = false;
    }

    /** Profile switches and menu toggles share this edge, not every config save. */
    public static void settingsChanged(boolean moduleEnabled) {
        if (!initialized) { initialize(moduleEnabled); return; }
        if (moduleEnabled && !enabled) showInstructions();
        else if (!moduleEnabled && enabled) dismiss();
        enabled = moduleEnabled;
    }

    public static void showInstructions() {
        shownAt = System.nanoTime();
        hideAt = shownAt + VISIBLE_NANOS;
        interactive = false;
        buttonHover.to(0, shownAt, false, 0);
    }

    public static void dismiss() {
        if (shownAt != 0) hideAt = Math.min(hideAt, System.nanoTime());
        interactive = false;
    }

    /** Call once after the screen, or after the HUD when no screen is open. */
    public static void render(GuiGraphicsExtractor g, double mouseX, double mouseY) {
        if (shownAt == 0) return;
        var config = BloodHelperClient.config();
        long now = System.nanoTime();
        if (now >= hideAt + (config.animations ? TRANSITION_NANOS : 0)) {
            shownAt = 0;
            interactive = false;
            return;
        }
        double entering = config.animations ? ease((now - shownAt) / (double)TRANSITION_NANOS) : 1;
        double leaving = now <= hideAt ? 1
                : 1 - ease((now - hideAt) / (double)TRANSITION_NANOS);
        double visibility = entering * leaving;
        int opacity = (int)Math.round(255 * visibility);
        if (opacity <= 0) return;

        // Wrap only after a language/resource change, never allocate layouts per frame.
        Object token = UiLanguage.cacheToken();
        if (languageToken != token || !config.language.equals(language)) {
            languageToken = token;
            language = config.language;
            title = CustomFont.medium().ellipsize(text("title"), 10, CLOSE_X - 38);
            dismissLabel = CustomFont.medium().ellipsize(text("dismiss"), 9, BUTTON_WIDTH - 12);
            instruction = CustomFont.regular().wrap(text("instruction"), BODY_SIZE, WIDTH - 24);
        }
        panelHeight = 66 + instruction.size() * BODY_LINE_HEIGHT;
        panelScale = Math.max(.1, Math.min(1, Math.min((g.guiWidth() - 24.) / WIDTH,
                (g.guiHeight() - 24.) / panelHeight)));
        panelX = (g.guiWidth() - WIDTH * panelScale) * .5;
        panelY = (g.guiHeight() - panelHeight * panelScale) * .5 + (1 - visibility) * 8;
        interactive = now < hideAt;
        double localX = (mouseX - panelX) / panelScale;
        double localY = (mouseY - panelY) / panelScale;
        int buttonY = buttonY();
        boolean buttonOver = contains(localX, localY, BUTTON_X, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT);
        double hover = buttonHover.to(buttonOver ? 1 : 0, now, config.animations, 130);

        g.nextStratum();
        g.pose().pushMatrix();
        g.pose().translate((float)panelX, (float)panelY);
        g.pose().scale((float)panelScale, (float)panelScale);
        UiDraw.rounded(g, 0, 2, WIDTH, panelHeight, 10, UiDraw.alpha(0, opacity / 4));
        LiquidGlass.surfaceMenu(g, 0, 0, WIDTH, panelHeight, 10,
                UiDraw.alpha(ThemeColors.surface(0xFF191C23), (int)(opacity * .97)), config);
        if (!"OUTLINE".equals(config.surfaceStyle))
            UiDraw.outline(g, 0, 0, WIDTH, panelHeight, 10,
                    UiDraw.alpha(ThemeColors.icon(config.accent), opacity / 3));
        UiIcons.draw(g, "info", 12, 11, 13, UiDraw.alpha(config.accent, opacity));
        CustomFont.medium().draw(g, title, 32, 12, 10, UiDraw.alpha(0xFFF1F1F3, opacity));
        boolean closeOver = contains(localX, localY, CLOSE_X, CLOSE_Y, CLOSE_SIZE, CLOSE_SIZE);
        if (closeOver) UiDraw.rounded(g, CLOSE_X, CLOSE_Y, CLOSE_SIZE, CLOSE_SIZE, 5,
                UiDraw.alpha(ThemeColors.surface(0xFF525661), opacity));
        UiIcons.draw(g, "close", CLOSE_X + 4, CLOSE_Y + 4, 10, UiDraw.alpha(0xFFD6D8DF, opacity));
        for (int i = 0; i < instruction.size(); i++) {
            String line = instruction.get(i);
            float x = (WIDTH - CustomFont.regular().width(line, BODY_SIZE)) * .5f;
            CustomFont.regular().draw(g, line, x, 33 + i * BODY_LINE_HEIGHT, BODY_SIZE,
                    UiDraw.alpha(0xFFE0E1E4, opacity));
        }
        int buttonColor = UiDraw.blend(ThemeColors.surface(0xFF3A3E48), config.accent, .16 + hover * .12);
        UiDraw.rounded(g, BUTTON_X, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT, 6, UiDraw.alpha(buttonColor, opacity));
        CustomFont.medium().draw(g, dismissLabel, (WIDTH - CustomFont.medium().width(dismissLabel, 9)) * .5f,
                buttonY + 5 - (float)(hover * .7), 9, UiDraw.alpha(0xFFF1F1F3, opacity));
        g.pose().popMatrix();
    }

    /** Capture card clicks so dismissing it cannot toggle the module behind it. */
    public static boolean click(MouseButtonEvent event) {
        if (!interactive || shownAt == 0 || System.nanoTime() >= hideAt) return false;
        double x = (event.x() - panelX) / panelScale, y = (event.y() - panelY) / panelScale;
        if (!contains(x, y, 0, 0, WIDTH, panelHeight)) return false;
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && (contains(x, y, CLOSE_X, CLOSE_Y, CLOSE_SIZE, CLOSE_SIZE)
                || contains(x, y, BUTTON_X, buttonY(), BUTTON_WIDTH, BUTTON_HEIGHT))) dismiss();
        return true;
    }

    private static int buttonY() { return panelHeight - BUTTON_BOTTOM - BUTTON_HEIGHT; }
    private static boolean contains(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
    private static double ease(double progress) { return 1 - Math.pow(1 - Math.clamp(progress, 0, 1), 3); }
    private static String text(String suffix) {
        return UiLanguage.text(Component.translatable("bloodhelper.resource_pack.setup." + suffix));
    }
}
