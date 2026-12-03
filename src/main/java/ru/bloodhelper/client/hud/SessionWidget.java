package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;

public final class SessionWidget {
    private record Row(String label, String value, int color) {}
    private static SessionTracker.Snapshot cachedData;
    private static String cachedLanguage, cachedMode;
    private static int cachedAccent, cachedFlags;
    private static List<Row> cachedRows = List.of();
    private SessionWidget() {}
    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var s = c.session;
        var data = preview ? new SessionTracker.Snapshot(s.mode, 12, 8, 3, 4, 1452, true) : SessionTracker.snapshot();
        boolean ffa = "FFA".equals(s.mode);
        List<Row> rows = rows(data, c);
        boolean waiting = !ffa && !data.killFeedAvailable();
        int contentY = c.hudTitle("session") ? 28 : 3;
        int width = 154, height = contentY - 1 + rows.size() * 16 + (waiting ? 14 : 0);
        HudRenderer.begin(g, "session", s.position, s.alignment, s.bottom, width, height);
        try {
            if (c.background && s.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("session")) {
                UiIcons.draw(g, "stats", 6, 5, 13, HudStyle.MUTED);
                HudStyle.strong(g, HudStyle.tr(c, "Сессия", "Session"), 24, 6, HudStyle.TEXT, s.shadow);
                String mode = "MEETUPS".equals(s.mode) ? HudStyle.tr(c, "Митапы", "Meetups") : s.mode;
                HudStyle.label(g, mode, width - 8 - HudStyle.labelWidth(mode), 7, HudStyle.FAINT, s.shadow);
            }
            int y = contentY;
            for (Row row : rows) {
                HudStyle.text(g, row.label(), 9, y, HudStyle.MUTED, s.shadow);
                HudStyle.strong(g, row.value(), width - 9 - HudStyle.strongWidth(row.value()), y, row.color(), s.shadow);
                y += 16;
            }
            if (waiting) HudStyle.label(g, HudStyle.fitLabel(HudStyle.tr(c, "Нет данных об убийствах", "Kill feed unavailable"), width - 18), 9, y, HudStyle.FAINT, s.shadow);
        } finally { g.pose().popMatrix(); }
    }
    /** Stats and clock labels change at most once per second, not at the display rate. */
    private static List<Row> rows(SessionTracker.Snapshot data, ClientConfig c) {
        var s = c.session;
        int flags = (s.showTime ? 1 : 0) | (s.showKd ? 2 : 0) | (s.showStreak ? 4 : 0);
        if (data.equals(cachedData) && java.util.Objects.equals(cachedLanguage, c.language)
                && java.util.Objects.equals(cachedMode, s.mode)
                && cachedAccent == c.accent && cachedFlags == flags) return cachedRows;
        boolean ffa = "FFA".equals(s.mode);
        List<Row> rows = new ArrayList<>();
        if (s.showTime) rows.add(new Row(HudStyle.tr(c, "Время", "Time"), duration(data.playSeconds()), HudStyle.TEXT));
        if (ffa) {
            rows.add(new Row(HudStyle.tr(c, "Всего убийств", "Total kills"), Integer.toString(data.kills()), HudStyle.TEXT));
            rows.add(new Row(HudStyle.tr(c, "С наградой", "Rewarded kills"), Integer.toString(data.rewardedKills()), c.accent));
        } else {
            rows.add(new Row(HudStyle.tr(c, "Убийства", "Kills"), data.killFeedAvailable() ? Integer.toString(data.kills()) : "—", HudStyle.TEXT));
            rows.add(new Row(HudStyle.tr(c, "Смерти", "Deaths"), Integer.toString(data.deaths()), HudStyle.TEXT));
            if (s.showKd) rows.add(new Row(HudStyle.tr(c, "У/С", "K/D"), data.killFeedAvailable()
                    ? data.deaths() == 0 ? data.kills() == 0 ? "0.00" : "∞"
                    : String.format(Locale.ROOT, "%.2f", (double)data.kills() / data.deaths()) : "—", HudStyle.MUTED));
            if (s.showStreak) rows.add(new Row(HudStyle.tr(c, "Серия", "Streak"), data.killFeedAvailable() ? Integer.toString(data.streak()) : "—", c.accent));
        }
        cachedData = data; cachedLanguage = c.language; cachedMode = s.mode; cachedAccent = c.accent; cachedFlags = flags;
        return cachedRows = List.copyOf(rows);
    }

    private static String duration(long seconds) {
        seconds = Math.max(0, seconds);
        long hours = seconds / 3600, minutes = seconds / 60 % 60;
        String tail = (minutes < 10 ? "0" : "") + minutes + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
        return hours == 0 ? tail : hours + ":" + tail;
    }
}
