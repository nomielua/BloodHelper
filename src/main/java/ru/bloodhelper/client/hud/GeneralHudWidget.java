package ru.bloodhelper.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.GeneralHudSettings.Metric;
import ru.bloodhelper.client.modules.PlayerMetrics;
import ru.bloodhelper.client.gui.UiDraw;
import java.util.Locale;

public final class GeneralHudWidget {
    private GeneralHudWidget() {}
    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var mc = Minecraft.getInstance(); long now = System.nanoTime();
        if (c.generalHud.enabled || preview) for (Metric metric : Metric.values()) {
            var s = c.generalHud.get(metric); if (!s.enabled && !preview) continue;
            if (metric == Metric.KEYS) { keys(g, c, s, preview); continue; }
            String value = switch (metric) {
                case FPS -> Integer.toString(preview ? 144 : mc.getFps());
                case CPS -> preview ? "8 | 4" : PlayerMetrics.LEFT.count(now) + " | " + PlayerMetrics.RIGHT.count(now);
                case RAM -> preview ? "2048 / 4096 MB" : (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + " / " + Runtime.getRuntime().maxMemory() / 1048576 + " MB";
                case COMPASS -> preview || mc.player == null ? "N · 180°" : compass(mc.player.getYRot());
                case PLAYTIME -> duration(preview ? 3723 : PlayerMetrics.seconds());
                case DAYS -> Long.toString(preview || mc.level == null ? 42 : Math.floorDiv(mc.level.getOverworldClockTime(), 24000));
                case SPEED -> String.format(Locale.ROOT, "%.2f %s", preview ? 5.61 : PlayerMetrics.speed(), HudStyle.tr(c, "бл/с", "b/s"));
                default -> "";
            };
            text(g, c, "generalHud." + metric.key(), s, HudStyle.tr(c, metric.ru, metric.en), value);
        }
        if (c.comboCounter.enabled || preview) text(g, c, "comboCounter", c.comboCounter,
                HudStyle.tr(c, "Комбо", "Combo"), (preview ? 4 : PlayerMetrics.COMBAT.combo(now, c.comboCounter.timeoutSeconds * 1_000_000_000L)) + "×");
    }
    private static void text(GuiGraphicsExtractor g, ClientConfig c, String key, ClientConfig.WidgetSettings s, String label, String value) {
        if (c.simpleHud) {
            String compact = switch(key){case "generalHud.ram"->"RAM "+value;case "generalHud.compass","generalHud.speed","generalHud.playtime"->value;case "generalHud.days"->HudStyle.tr(c,"День ","Day ")+value;default->label+" "+value;};
            int width = HudStyle.width(compact) + 4;
            HudRenderer.begin(g,key,s.position,s.alignment,s.bottom,width,14);
            try { HudStyle.text(g,compact,2,2,HudStyle.TEXT,s.shadow); } finally { g.pose().popMatrix(); }
            return;
        }
        int width = Math.max(72, Math.max(HudStyle.strongWidth(value), c.hudTitle(key) ? HudStyle.strongWidth(label) : 0) + 16);
        int height = c.hudTitle(key) ? 38 : 24;
        HudRenderer.begin(g, key, s.position, s.alignment, s.bottom, width, height);
        try {
            if (c.background && s.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle(key)) HudStyle.label(g, label, 8, 6, HudStyle.MUTED, s.shadow);
            HudStyle.strong(g, value, 8, c.hudTitle(key) ? 21 : 7, HudStyle.TEXT, s.shadow);
        } finally { g.pose().popMatrix(); }
    }
    private static void keys(GuiGraphicsExtractor g, ClientConfig c, ClientConfig.WidgetSettings s, boolean preview) {
        var o = Minecraft.getInstance().options;
        var bindings = new net.minecraft.client.KeyMapping[]{o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump, o.keyAttack, o.keyUse};
        int[] x = {30, 2, 30, 58, 2, 2, 44}, y = {2, 30, 30, 30, 58, 80, 80};
        HudRenderer.begin(g, "generalHud.keys", s.position, s.alignment, s.bottom, 86, 103);
        try {
            if (!"LETTERS".equals(c.generalHud.keysStyle) && c.background && s.background) HudStyle.panel(g, 86, 103, c);
            for (int i = 0; i < bindings.length; i++) {
                int w = i == 4 ? 82 : i > 4 ? 40 : 26, h = i >= 4 ? 20 : 26;
                boolean down = preview ? i == 0 || i == 5 : Minecraft.getInstance().gui.screen() == null && bindings[i].isDown();
                if (!c.simpleHud && !"LETTERS".equals(c.generalHud.keysStyle)) UiDraw.rounded(g, x[i], y[i], w, h, 4, down ? c.accent : 0x553F3F46);
                String label = i == 5 ? "LMB" : i == 6 ? "RMB" : ru.bloodhelper.client.modules.KeyLabels.label(bindings[i].saveString(), HudStyle.tr(c, "Пробел", "Space"));
                label = HudStyle.fitStrong(label, w - 4);
                int tx = x[i] + (w - HudStyle.strongWidth(label)) / 2, ty = y[i] + (h - 10) / 2;
                if (c.simpleHud) {
                    HudStyle.strong(g,label,tx,ty,down?c.accent:HudStyle.TEXT,s.shadow);
                } else if ("LETTERS".equals(c.generalHud.keysStyle)) {
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
                        if (dx != 0 || dy != 0) HudStyle.strong(g, label, tx + dx, ty + dy, 0xE0101118, false);
                    HudStyle.strong(g, label, tx, ty, down ? c.accent : HudStyle.TEXT, false);
                } else HudStyle.strong(g, label, tx, ty, HudStyle.TEXT, s.shadow);
            }
        } finally { g.pose().popMatrix(); }
    }
    public static String duration(long seconds) { return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60); }
    public static String compass(float yaw) {
        double degrees = (yaw % 360 + 360) % 360;
        String[] directions = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        return directions[(int)Math.floor((degrees + 22.5) / 45) % 8] + " · " + Math.round(degrees) % 360 + "°";
    }
}
