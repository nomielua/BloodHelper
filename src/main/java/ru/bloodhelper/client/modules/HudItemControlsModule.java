package ru.bloodhelper.client.modules;

import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.HudItemControlsSettings;
import ru.bloodhelper.client.config.HudItemControlsSettings.Placement;

/** Reads only server/vanilla HUD data; never changes health, item state or commands. */
public final class HudItemControlsModule {
    private HudItemControlsModule() { }
    public static float hudFov = 70;
    public static HudItemControlsSettings settings() { return BloodHelperClient.config().hudItemControls; }
    public static void renderHotbar(GuiGraphicsExtractor g) {
        var c = Minecraft.getInstance(); var s = settings().hotbar;
        if (c.player == null || c.player.isSpectator() || c.gui.hud.isHidden() || (!s.markersEnabled && !s.keysEnabled)) return;
        int left = g.guiWidth() / 2 - 91, top = g.guiHeight() - 22;
        for (int i = 0; i < 9; i++) {
            int x = left + 3 + 20 * i;
            if (s.markersEnabled && s.marked[i]) {
                int y = top + (s.markerEdge == HudItemControlsSettings.Edge.TOP ? 1 : 20);
                int color = ((int)Math.round(s.markerOpacity * 255) << 24) | s.colors[i];
                g.fill(x, y, x + 16, y + 2, color);
            }
            if (s.keysEnabled) {
                var key = c.options.keyHotbarSlots[i];
                String label = key.isUnbound() ? "—" : key.getTranslatedKeyMessage().getString();
                // saveString follows remaps (including mouse buttons); never assume 1..9.
                if (key.saveString().startsWith("key.mouse.")) {
                    String suffix = key.saveString().substring("key.mouse.".length());
                    label = switch (suffix) { case "left" -> "M1"; case "right" -> "M2"; case "middle" -> "M3"; default -> "M" + suffix; };
                }
                float scale = (float)Math.min(s.keyScale, 18.0 / Math.max(1, c.font.width(label)));
                int y = top + (s.keyEdge == HudItemControlsSettings.Edge.TOP ? -8 : 13) + s.keyOffset;
                y = Math.clamp(y, 0, Math.max(0, g.guiHeight() - (int)Math.ceil(9 * scale)));
                g.pose().pushMatrix();
                try {
                    g.pose().translate(x + 8 - c.font.width(label) * scale / 2, y);
                    g.pose().scale(scale, scale);
                    g.text(c.font, label, 0, 0, ((int)Math.round(s.keyOpacity * 255) << 24) | 0xFFFFFF, true);
                } finally { g.pose().popMatrix(); }
            }
        }
    }
    public static void transform(GuiGraphicsExtractor g, Placement p, float vanillaX, float vanillaY, float left, float top, float width, float height) {
        var box = HudItemControlsSettings.fit(p, g.guiWidth(), g.guiHeight(), width, height);
        g.pose().translate(box.x() - left * box.scale(), box.y() - top * box.scale());
        g.pose().scale(box.scale(), box.scale());
        g.pose().translate(-vanillaX, -vanillaY);
    }
    private record ScoreLine(Component name, Component value) { }
    public static void renderScoreboard(GuiGraphicsExtractor g, Objective objective) {
        var c = Minecraft.getInstance(); var s = settings().scoreboard;
        var board = objective.getScoreboard(); var format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        var lines = board.listPlayerScores(objective).stream().filter(e -> !e.isHidden())
                .sorted(Comparator.comparingInt(PlayerScoreEntry::value).reversed().thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER))
                .limit(15).map(e -> new ScoreLine(PlayerTeam.formatNameForTeam(board.getPlayersTeam(e.owner()), e.ownerName()), e.formatValue(format))).toList();
        int width = c.font.width(objective.getDisplayName());
        for (var line : lines) width = Math.max(width, c.font.width(line.name) + (c.font.width(line.value) == 0 ? 0 : c.font.width(line.value) + 6));
        width += 8;
        int row = 9 + s.lineSpacing, height = row * (lines.size() + 1) + 6;
        float scale = (float)Math.min(s.scale, Math.min((g.guiWidth() - 4.0) / width, (g.guiHeight() - 4.0) / height));
        scale = Math.max(.01f, scale);
        float x = HudItemControlsSettings.placed(s.x, g.guiWidth(), width * scale), y = HudItemControlsSettings.placed(s.y, g.guiHeight(), height * scale);
        g.pose().pushMatrix();
        try {
            g.pose().translate(x, y); g.pose().scale(scale, scale);
            if (s.backgroundOpacity > 0) g.fill(0, 0, width, height, ((int)Math.round(s.backgroundOpacity * 255) << 24) | s.backgroundColor);
            g.text(c.font, objective.getDisplayName(), (width - c.font.width(objective.getDisplayName())) / 2, 3, 0xFFFFFFFF, false);
            for (int i = 0; i < lines.size(); i++) {
                var line = lines.get(i); int ly = 3 + (i + 1) * row;
                g.text(c.font, line.name, 4, ly, 0xFFFFFFFF, false);
                g.text(c.font, line.value, width - 4 - c.font.width(line.value), ly, 0xFFFFFFFF, false);
            }
        } finally { g.pose().popMatrix(); }
    }
    public static boolean replacesHearts() { var s = settings().health; return s.enabled && s.replaceVanilla; }
    public static void renderHealth(GuiGraphicsExtractor g) {
        var c = Minecraft.getInstance(); var s = settings().health;
        if (!s.enabled || c.player == null || c.gui.hud.isHidden() || c.player.isSpectator() || c.gameMode == null || !c.gameMode.canHurtPlayer()) return;
        float health = Math.max(0, c.player.getHealth()), maximum = Math.max(1, c.player.getMaxHealth()), absorption = Math.max(0, c.player.getAbsorptionAmount());
        int normalHearts = Math.min(100, (int)Math.ceil(maximum / 2)), goldenHearts = Math.min(100, (int)Math.ceil(absorption / 2));
        String normal = number(health) + " / " + number(maximum), golden = absorption > 0 ? "  +" + number(absorption) : "";
        int width = s.style == HudItemControlsSettings.HealthStyle.HEARTS ? Math.min(10, normalHearts + goldenHearts) * 9 : Math.max(100, c.font.width(normal + golden));
        int height = s.style == HudItemControlsSettings.HealthStyle.HEARTS ? ((normalHearts + goldenHearts + 9) / 10) * 10 : s.style == HudItemControlsSettings.HealthStyle.BAR ? 22 : 10;
        float scale = (float)Math.min(s.scale, Math.min(g.guiWidth() / (double)Math.max(1, width), g.guiHeight() / (double)Math.max(1, height)));
        g.pose().pushMatrix();
        try {
            g.pose().translate(HudItemControlsSettings.placed(s.x, g.guiWidth(), width * scale), HudItemControlsSettings.placed(s.y, g.guiHeight(), height * scale)); g.pose().scale(scale, scale);
            if (s.style == HudItemControlsSettings.HealthStyle.HEARTS) {
                for (int i = 0; i < normalHearts + goldenHearts; i++) {
                    boolean gold = i >= normalHearts; float amount = gold ? absorption - (i - normalHearts) * 2 : health - i * 2;
                    int x = (i % 10) * 9, y = (i / 10) * 10;
                    heart(g, "container", x, y);
                    if (amount > 0) heart(g, (gold ? "absorbing_" : "") + (amount <= 1 ? "half" : "full"), x, y);
                }
            } else {
                if (s.style == HudItemControlsSettings.HealthStyle.BAR) {
                    g.fill(0, 0, width, 7, 0xB024242A); g.fill(0, 0, (int)Math.round(width * Math.min(1, health / maximum)), 7, 0xFFED646C);
                    if (absorption > 0) g.fill(0, 8, (int)Math.round(width * Math.min(1, absorption / maximum)), 11, 0xFFFFCD59);
                }
                int ty = s.style == HudItemControlsSettings.HealthStyle.BAR ? 13 : 0;
                g.text(c.font, normal, 0, ty, 0xFFFFFFFF, true);
                if (absorption > 0) g.text(c.font, golden, c.font.width(normal), ty, 0xFFFFCD59, true);
            }
        } finally { g.pose().popMatrix(); }
    }
    private static String number(float value) { return value == (int)value ? Integer.toString((int)value) : String.format(java.util.Locale.ROOT, "%.1f", value); }
    private static void heart(GuiGraphicsExtractor g, String name, int x, int y) { g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/heart/" + name), x, y, 9, 9); }
}
