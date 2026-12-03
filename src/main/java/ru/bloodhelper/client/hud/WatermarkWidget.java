package ru.bloodhelper.client.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;

/** A measured island or independently positioned capsules. */
public final class WatermarkWidget {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static long joinedAt;
    private WatermarkWidget() {}
    public static void joined() { joinedAt = System.nanoTime(); }
    public static void disconnected() { joinedAt = 0; }
    public static void render(GuiGraphicsExtractor g, ClientConfig config, boolean preview) {
        var settings = config.watermark;
        var client = Minecraft.getInstance();
        int ping = -1, online = -1;
        if (client.getConnection() != null) {
            if (client.player != null) {
                var info = client.getConnection().getPlayerInfo(client.player.getUUID());
                if (info != null) ping = info.getLatency();
            }
            online = client.getConnection().getListedOnlinePlayers().size();
        }
        boolean hideServer = config.streamer.hidesServerAddress();
        boolean hideCoordinates = config.streamer.hidesCoordinates();
        var coordinates = WatermarkText.coordinates(settings, hideCoordinates, preview, () -> {
            if (client.player == null) return null;
            var position = client.player.blockPosition();
            return new WatermarkText.Coordinates(position.getX(), position.getY(), position.getZ());
        });
        String server = !hideServer && settings.showServer && client.getCurrentServer() != null
                ? client.getCurrentServer().ip : "";
        long seconds = joinedAt == 0 ? 0 : Math.max(0, (System.nanoTime() - joinedAt) / 1_000_000_000L);
        var data = preview
                ? new WatermarkText.Snapshot(140, 10, "play.example.org", false, 24, "12:30:08", 5025, coordinates)
                : new WatermarkText.Snapshot(Math.max(0, client.getFps()), ping, server,
                        client.hasSingleplayerServer(), online,
                        settings.showClock ? LocalTime.now().format(CLOCK) : "", seconds, coordinates);
        var parts = WatermarkText.parts(settings, data, hideServer, hideCoordinates, "ru".equals(config.language));
        if (!config.hudTitle("watermark")) parts = parts.stream().filter(p -> p.kind() != WatermarkText.Kind.BRAND).toList();
        if (parts.isEmpty()) return;
        if (config.simpleHud) {
            // Preserve separate widget placement; paint only essential selected values.
            var essential = parts.stream().filter(p -> p.kind() == WatermarkText.Kind.FPS || p.kind() == WatermarkText.Kind.PING
                    || p.kind() == WatermarkText.Kind.SERVER || p.kind() == WatermarkText.Kind.COORDINATES).toList();
            if (essential.isEmpty()) return;
            if ("SEPARATE".equals(settings.layout)) {
                for (var part:essential) {
                    String key=part.kind().name().toLowerCase(java.util.Locale.ROOT);
                    HudRenderer.begin(g,"watermark."+key,settings.partPosition(key),"LEFT",false,HudStyle.width(part.text())+4,14);
                    try { HudStyle.text(g,part.text(),2,2,HudStyle.TEXT,settings.shadow); } finally {g.pose().popMatrix();}
                }
            } else {
                String line=String.join("  ·  ",essential.stream().map(WatermarkText.Part::text).toList());
                HudRenderer.begin(g,"watermark",settings.position,settings.alignment,settings.bottom,HudStyle.width(line)+4,14);
                try {HudStyle.text(g,line,2,2,HudStyle.TEXT,settings.shadow);} finally {g.pose().popMatrix();}
            }
            return;
        }
        if ("SEPARATE".equals(settings.layout)) {
            for (var part : parts) {
                String key = part.kind().name().toLowerCase(java.util.Locale.ROOT);
                var cell = WatermarkLayout.create(java.util.List.of(part), 440, true, HudStyle::strongWidth).cells().getFirst();
                HudRenderer.begin(g, "watermark." + key, settings.partPosition(key), "LEFT", false, cell.width(), WatermarkLayout.HEIGHT);
                try {
                    if (settings.background && config.background && config.backgroundAlpha > 0)
                        HudStyle.surface(g, 0, 0, cell.width(), WatermarkLayout.HEIGHT, 7, config);
                    if (part.kind() == WatermarkText.Kind.BRAND) emblem(g, 7, 7, ThemeColors.accent());
                    else icon(g, part.kind(), 7, 7, ThemeColors.accent());
                    HudStyle.strong(g, part.text(), WatermarkLayout.TEXT_X, 8, HudStyle.TEXT, settings.shadow);
                } finally { g.pose().popMatrix(); }
            }
            return;
        }
        var layout = WatermarkLayout.create(parts, 440, "SEPARATE".equals(settings.layout), HudStyle::strongWidth);
        HudRenderer.begin(g, "watermark", settings.position, settings.alignment, settings.bottom, layout.width(), layout.height());
        try {
            int accent = ThemeColors.accent();
            boolean surface = settings.background && config.background && config.hudDetails && config.backgroundAlpha > 0;
            if (surface && !layout.separate()) {
                HudStyle.surface(g, 0, 0, layout.width(), layout.height(), 9, config);
                if (!"OUTLINE".equals(config.surfaceStyle) && !"LIQUID_GLASS".equals(config.surfaceStyle))
                    UiDraw.outline(g, 0, 0, layout.width(), layout.height(), 9,
                            UiDraw.alpha(accent, config.backgroundAlpha / 5));
            }
            WatermarkLayout.Cell previous = null;
            for (var cell : layout.cells()) {
                int x = cell.x(), y = cell.y();
                boolean brand = cell.kind() == WatermarkText.Kind.BRAND;
                if (surface && layout.separate()) {
                    HudStyle.surface(g, x, y, cell.width(), WatermarkLayout.HEIGHT, 7, config);
                    if (brand && !"OUTLINE".equals(config.surfaceStyle) && !"LIQUID_GLASS".equals(config.surfaceStyle)) {
                        UiDraw.rounded(g, x, y, cell.width(), WatermarkLayout.HEIGHT, 7,
                                UiDraw.alpha(accent, config.backgroundAlpha / 14));
                        UiDraw.outline(g, x, y, cell.width(), WatermarkLayout.HEIGHT, 7,
                                UiDraw.alpha(accent, config.backgroundAlpha / 4));
                    }
                }
                if (!layout.separate() && previous != null && previous.y() == y)
                    g.fill(x - 1, y + 6, x, y + WatermarkLayout.HEIGHT - 6, ThemeColors.line());
                if (brand) emblem(g, x + 7, y + 7, accent);
                else icon(g, cell.kind(), x + 7, y + 7, accent);
                HudStyle.strong(g, cell.text(), x + WatermarkLayout.TEXT_X, y + 8, HudStyle.TEXT, settings.shadow);
                previous = cell;
            }
        }
        finally { g.pose().popMatrix(); }
    }

    private static void emblem(GuiGraphicsExtractor g, int x, int y, int accent) {
        ru.bloodhelper.client.gui.BrandLogo.draw(g, x, y + 2, 13);
    }

    private static void icon(GuiGraphicsExtractor g, WatermarkText.Kind kind, int x, int y, int accent) {
        int color = ThemeColors.icon(accent);
        if (kind == WatermarkText.Kind.PING) {
            for (int bar = 0; bar < 3; bar++)
                UiDraw.rounded(g, x + 1 + bar * 4, y + 8 - bar * 3, 2, 4 + bar * 3, 1, color);
        } else if (kind == WatermarkText.Kind.SERVER) {
            for (int row = 0; row < 2; row++) {
                UiDraw.outline(g, x, y + 1 + row * 6, 12, 5, 1, color);
                g.fill(x + 2, y + 3 + row * 6, x + 4, y + 4 + row * 6, color);
            }
        } else if (kind == WatermarkText.Kind.COORDINATES) {
            UiDraw.outline(g, x + 3, y + 3, 7, 7, 3, color);
            g.fill(x + 6, y, x + 7, y + 4, color);
            g.fill(x + 6, y + 9, x + 7, y + 13, color);
            g.fill(x, y + 6, x + 4, y + 7, color);
            g.fill(x + 9, y + 6, x + 13, y + 7, color);
        } else {
            UiIcons.draw(g, switch (kind) {
                case FPS -> "performance";
                case CLOCK -> "clock";
                case SESSION -> "session";
                case ONLINE -> "profiles";
                default -> "info";
            }, x - 1, y - 1, 14, accent);
        }
    }
}
