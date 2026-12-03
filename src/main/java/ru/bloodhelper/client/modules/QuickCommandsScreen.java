package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.QuickCommandsSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.LiquidGlass;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Four curved sectors, one explicit click per action; opening/releasing MMB never sends anything. */
public final class QuickCommandsScreen extends Screen {
    private static final Identifier SECTOR = Identifier.fromNamespaceAndPath("bloodhelper", "textures/gui/quick_sector.png");
    private static final Identifier EDGE = Identifier.fromNamespaceAndPath("bloodhelper", "textures/gui/quick_sector_edge.png");
    private static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};
    private final QuickCommandWheelState state;
    private final ClientPacketListener connection;
    private final float[] hover = new float[4];
    private final long openedAt = System.nanoTime();
    private long previousFrame = openedAt, closedAt;

    public QuickCommandsScreen(QuickCommandsSettings settings) {
        super(Component.literal("Quick Commands"));
        state = new QuickCommandWheelState(settings);
        connection = Minecraft.getInstance().getConnection();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {}

    private float baseScale() { return Math.min(1.1f, Math.max(.3f, (Math.min(width, height) - 44f) / 280f)); }
    private float progress(long now) {
        if (!BloodHelperClient.config().animations) return closedAt == 0 ? 1 : 0;
        double t = closedAt == 0 ? Math.clamp((now - openedAt) / 160_000_000., 0, 1)
                : 1 - Math.clamp((now - closedAt) / 95_000_000., 0, 1);
        return (float)(1 - Math.pow(1 - t, 3));
    }

    @Override public void tick() {
        if (minecraft.player == null || minecraft.getConnection() != connection
                || !BloodHelperClient.config().quickCommands.enabled) closeNow();
        else if (closedAt != 0 && progress(System.nanoTime()) <= 0) closeNow();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        double dt = Math.clamp((now - previousFrame) / 1_000_000_000., 0, .05);
        previousFrame = now;
        float progress = progress(now), base = baseScale(), scale = base * (.91f + .09f * progress);
        int active = closedAt == 0 ? sector(mouseX, mouseY) : -1;
        g.fill(0, 0, width, height, UiDraw.alpha(0x08090C, Math.round(90 * progress)));
        g.pose().pushMatrix();
        try {
            g.pose().translate(width / 2f, height / 2f);
            g.pose().scale(scale, scale);
            int backdrop = UiDraw.alpha(ThemeColors.surface(0xFF15151B), Math.round(180 * progress));
            // Glass metadata supports a 63px radius. Scale a true circle instead
            // of passing 127 and getting a rounded square after the radius clamp.
            g.pose().pushMatrix();
            try {
                g.pose().scale(127f / 63f, 127f / 63f);
                LiquidGlass.surface(g, -63, -63, 126, 126, 63, backdrop, BloodHelperClient.config());
            } finally { g.pose().popMatrix(); }
            for (int i = 0; i < 4; i++) {
                boolean enabled = state.action(i) != null;
                float target = active == i && enabled ? 1 : 0;
                hover[i] += (target - hover[i]) * (float)(BloodHelperClient.config().animations ? 1 - Math.exp(-18 * dt) : 1);
                float lift = hover[i] * 3;
                g.pose().pushMatrix();
                try {
                    g.pose().translate(DX[i] * lift, DY[i] * lift);
                    g.pose().rotate((float)(i * Math.PI / 2));
                    int fill = UiDraw.blend(ThemeColors.surface(0xFF444450), ThemeColors.accent(), hover[i] * .48);
                    blit(g, SECTOR, UiDraw.alpha(fill, Math.round((enabled ? 225 : 115) * progress)));
                    int edge = UiDraw.blend(ThemeColors.surface(0xFFB0B0B9), ThemeColors.accent(), hover[i]);
                    blit(g, EDGE, UiDraw.alpha(edge, Math.round((80 + 140 * hover[i]) * progress)));
                } finally { g.pose().popMatrix(); }
                float x = DX[i] * (84 + lift), y = DY[i] * (84 + lift);
                String label = StreamerMode.hideChat() ? tr("Слот ", "Slot ") + (i + 1)
                        : enabled ? state.label(i) : tr("Пусто", "Empty");
                float available = i % 2 == 0 ? 142 : 72;
                label = CustomFont.medium().ellipsize(label, 12, available);
                centered(g, label, x, y - 9, 12, UiDraw.alpha(enabled ? 0xFFF1F1F5 : 0xFF898991, Math.round(255 * progress)));
                String type = enabled ? state.action(i).command() ? tr("КОМАНДА", "COMMAND") : tr("В ЧАТ", "CHAT") : "—";
                centered(g, type, x, y + 8, 8, UiDraw.alpha(ThemeColors.text(0xFFAAAAAF), Math.round(210 * progress)));
            }
            boolean central = Math.hypot((mouseX - width / 2f) / base, (mouseY - height / 2f) / base) < 40;
            UiDraw.outline(g, -37, -37, 74, 74, 37, UiDraw.alpha(ThemeColors.accent(), Math.round((central ? 160 : 60) * progress)));
            centered(g, "×", 0, -18, 23, UiDraw.alpha(0xFFE6E6EC, Math.round(255 * progress)));
            centered(g, tr("Отмена", "Cancel"), 0, 9, 10, UiDraw.alpha(0xFFABABB4, Math.round(255 * progress)));
        } finally { g.pose().popMatrix(); }
        centered(g, tr("ЛКМ — выбрать  ·  Esc — закрыть", "Click to choose  ·  Esc to close"),
                width / 2f, Math.min(height - 15, height / 2f + 137 * base), 10,
                UiDraw.alpha(0xFFE0E0E6, Math.round(220 * progress)));
    }

    private static void blit(GuiGraphicsExtractor g, Identifier texture, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, texture, -128, -128, 0, 0, 256, 256, 512, 512, 512, 512, color);
    }

    private static void centered(GuiGraphicsExtractor g, String label, float x, float y, float size, int color) {
        CustomFont.medium().draw(g, label, x - CustomFont.medium().width(label, size) / 2, y, size, color);
    }

    private int sector(double x, double y) {
        float scale = baseScale() * (.91f + .09f * progress(System.nanoTime()));
        return QuickCommandWheelState.sector((x - width / 2.) / scale, (y - height / 2.) / scale);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (closedAt != 0) return true;
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT || event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE) {
            onClose(); return true;
        }
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return true;
        int selected = sector(event.x(), event.y());
        if (selected < 0) { onClose(); return true; }
        if (!BloodHelperClient.config().quickCommands.enabled || minecraft.getConnection() != connection) {
            onClose(); return true;
        }
        onClose();
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { onClose(); return true; }
        return true;
    }
    @Override public void onClose() { state.cancel(); beginClose(); }
    private void beginClose() { if (closedAt == 0) closedAt = System.nanoTime(); }
    private void closeNow() { state.cancel(); if (minecraft.gui.screen() == this) minecraft.gui.setScreen(null); }
}
