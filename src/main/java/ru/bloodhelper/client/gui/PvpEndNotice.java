package ru.bloodhelper.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.hud.HudStyle;

/** A short, noninteractive center notice owned by PvP Timer, independent of Notifications. */
public final class PvpEndNotice {
    private static final long HOLD_NANOS = 3_000_000_000L;
    private static final long FADE_NANOS = 200_000_000L;
    private static long shownAt;

    private PvpEndNotice() {}

    public static void show() {
        var screen = Minecraft.getInstance().gui.screen();
        shownAt = screen == null || screen instanceof net.minecraft.client.gui.screens.ChatScreen ? System.nanoTime() : 0;
    }
    public static void clear() { shownAt = 0; }
    public static boolean visible() { return shownAt != 0 && System.nanoTime() - shownAt < HOLD_NANOS + FADE_NANOS; }

    /** Called after the HUD or after the open screen, exactly once per frame. */
    public static void render(GuiGraphicsExtractor g) {
        if (shownAt == 0) return;
        var client = Minecraft.getInstance();
        var config = BloodHelperClient.config();
        if (!config.pvpTimerEnabled() || !config.pvp.endNotification || client.player == null
                || client.level == null || !client.player.isAlive()) { clear(); return; }
        long age = System.nanoTime() - shownAt;
        if (age >= HOLD_NANOS + (config.animations ? FADE_NANOS : 0)) { clear(); return; }
        // Keep inventory slots and item tooltips clear; the notice still expires normally.
        if (client.gui.hud.isHidden()) return;
        if (client.gui.screen() != null && !(client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { clear(); return; }
        double visibility = config.animations
                ? ease(age / (double)FADE_NANOS) * (1 - ease((age - HOLD_NANOS) / (double)FADE_NANOS)) : 1;
        int alpha = (int)Math.round(255 * visibility);
        if (alpha <= 0) return;
        String title = HudStyle.tr(config, "PvP режим завершён", "PvP mode ended");
        var font = CustomFont.medium();
        int width = (int)Math.ceil(font.width(title, 8)) + 26, height = 18;
        float scale = (float)Math.min(1, Math.min((g.guiWidth() - 8.) / width, (g.guiHeight() - 8.) / height));
        if (scale <= 0) return;
        g.nextStratum();
        g.pose().pushMatrix();
        try {
            g.pose().translate((g.guiWidth() - width * scale) / 2,
                    (float)((g.guiHeight() - height * scale) / 2 + (1 - visibility) * 5));
            g.pose().scale(scale, scale);
            // Use the shared HUD material, including Liquid Glass and animated opacity.
            HudStyle.surface(g, 0, 0, width, height, 5, config, visibility);
            UiIcons.draw(g, "check", 6, 4, 10, UiDraw.alpha(config.accent, alpha));
            font.draw(g, title, 20, 5, 8, UiDraw.alpha(HudStyle.TEXT, alpha));
        } finally { g.pose().popMatrix(); }
    }

    private static double ease(double value) { return 1 - Math.pow(1 - Math.clamp(value, 0, 1), 3); }
}
