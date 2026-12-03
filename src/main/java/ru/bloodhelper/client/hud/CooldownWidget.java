package ru.bloodhelper.client.hud;

import ru.bloodhelper.client.gui.RenderQuality;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.modules.CombatHudModule;

/** Compact item rows; the timer always keeps its own measured space. */
public final class CooldownWidget {
    private static final int HEADER = 21;
    private static final int ROW = 23;
    private static final int BOTTOM = 0;
    private static final int MORE = 15;
    private static final int MAX_ROWS = 12;
    private static final int TEXT_X = 25;
    private static final int RIGHT = 7;
    private static final int COMPACT_HEIGHT = 22;
    private static final int COMPACT_STEP = 25;
    private static final int COMPACT_TEXT_X = 24;

    private static final HudMotion motion=new HudMotion();
    public static void resetMotion() { motion.reset(); }
    private CooldownWidget() {}

    public static void render(GuiGraphicsExtractor g, List<CooldownTracker.Entry> entries, ClientConfig c) {
        if (entries.isEmpty()) return;
        if (!"DETAILED".equals(c.cooldowns.layout)) {
            renderCompact(g, entries, c);
            return;
        }
        var settings = c.cooldowns;
        String title = HudStyle.tr(c, "Перезарядки", "Cooldowns");
        String total = Integer.toString(entries.size());
        int width = 86;
        for (var entry : entries) {
            int nameWidth = settings.showNames ? Math.min(112, HudStyle.width(label(entry))) + 8 : 0;
            width = Math.max(width, TEXT_X + nameWidth + Math.max(HudStyle.strongWidth(time(entry.seconds())),HudStyle.strongWidth(time(99.9))) + RIGHT);
        }
        if (c.hudTitle("cooldowns")) width = Math.max(width, HudStyle.width(title) + HudStyle.labelWidth(total) + 38);
        int headerHeight = c.hudTitle("cooldowns") ? HEADER : 0;
        String motionPrefix = c.hudTitle("cooldowns") ? "details." : "minimal.";

        // Limit rows using the requested scale after its horizontal viewport fit. Adding
        // the footer must remove a row when necessary, rather than pushing it offscreen.
        var position = CombatHudModule.combatLayout(c)
                ? CombatHudModule.pose("cooldowns", settings.position, settings.alignment, settings.bottom, c).position
                : settings.position;
        double scale = HudLayout.scale(g.guiWidth(), g.guiHeight(), width, 1, position.scale);
        int available = (int)Math.floor(Math.max(1, g.guiHeight() - 16) / scale);
        int capacity = Math.max(1, Math.min(MAX_ROWS, (available - headerHeight - BOTTOM) / ROW));
        boolean overflow = entries.size() > capacity;
        if (overflow) capacity = Math.max(1, Math.min(MAX_ROWS,
                (available - headerHeight - BOTTOM - MORE) / ROW));
        int count = Math.min(entries.size(), capacity);
        int hidden = entries.size() - count;
        long now=System.nanoTime();
        var screen=net.minecraft.client.Minecraft.getInstance().gui.screen();
        boolean animate=c.animations&&!(screen instanceof ru.bloodhelper.client.gui.HudEditorScreen)&&!(screen instanceof net.minecraft.client.gui.screens.ChatScreen);
        int height=(int)Math.round(motion.value(motionPrefix+"height",headerHeight+count*ROW+BOTTOM+(hidden>0?MORE:0),now,animate, RenderQuality.animationMillis(140)));

        HudRenderer.begin(g, "cooldowns", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (c.hudTitle("cooldowns")) {
                if (settings.background) HudStyle.surface(g, 0, 0, width, 18, 6, c);
                clock(g, 5, 4, HudStyle.MUTED);
                HudStyle.separator(g, 18, 0, 18);
                HudStyle.strong(g, title, TEXT_X, 5, HudStyle.TEXT, settings.shadow);
                HudStyle.label(g, total, width - RIGHT - HudStyle.labelWidth(total), 5,
                        HudStyle.FAINT, settings.shadow);
            }

            g.enableScissor(0,headerHeight,width,height);
            for (int i = 0; i < count; i++) {
                var entry = entries.get(i);
                int y=(int)Math.round(motion.value(motionPrefix+"row."+entry.group(),headerHeight+i*ROW,now,animate, RenderQuality.animationMillis(140)));
                if (settings.background) HudStyle.surface(g, 0, y, width, 20, 5, c);
                if (entry.known() && !entry.item().isEmpty()) {
                    g.pose().pushMatrix();
                    g.pose().translate(4, y + 3);
                    g.pose().scale(.75f, .75f);
                    g.item(entry.item(), 0, 0);
                    g.pose().popMatrix();
                } else clock(g, 5, y + 4, HudStyle.MUTED);
                if (c.hudTitle("cooldowns")) HudStyle.separator(g, 19, y, 20);

                String remaining = time(entry.seconds());
                int timerX = width - RIGHT - HudStyle.strongWidth(remaining);
                int textY = y + 3;
                if (settings.showNames) {
                    HudStyle.text(g, HudStyle.fit(label(entry), Math.max(0, timerX - TEXT_X - 6)),
                            TEXT_X, textY, HudStyle.TEXT, settings.shadow);
                }
                HudStyle.strong(g, remaining, timerX, textY, HudStyle.MUTED, settings.shadow);
                if (settings.showProgress) HudStyle.progress(g, "cooldown." + entry.group(), TEXT_X, y + 17,
                        width - TEXT_X - RIGHT, entry.remaining(), c.accent);
            }

            if (hidden > 0) {
                if (settings.background) HudStyle.surface(g, 0, headerHeight + count * ROW, width, MORE, 5, c);
                String more = HudStyle.tr("Ещё ", "+ ") + hidden;
                if (!"ru".equals(c.language)) more += " more";
                HudStyle.label(g, HudStyle.fitLabel(more, width - 18), 9,
                        headerHeight + count * ROW + 1, HudStyle.MUTED, settings.shadow);
            }
            g.disableScissor();
        } finally {
            g.pose().popMatrix();
        }
    }

    /** Each item owns a fitted pill; the HUD editor still moves the stack as one widget. */
    private static void renderCompact(GuiGraphicsExtractor g, List<CooldownTracker.Entry> entries, ClientConfig c) {
        var settings = c.cooldowns;
        int width = 0;
        for (var entry : entries) width = Math.max(width, compactWidth(entry));
        var position = settings.position;
        String alignment = settings.alignment;
        if (CombatHudModule.combatLayout(c)) {
            var pose = CombatHudModule.pose("cooldowns", position, alignment, settings.bottom, c);
            position = pose.position; alignment = pose.alignment;
        }
        double scale = HudLayout.scale(g.guiWidth(), g.guiHeight(), width, 1, position.scale);
        int available = (int)Math.floor(Math.max(1, g.guiHeight() - 16) / scale);
        int capacity = Math.max(1, Math.min(MAX_ROWS, (available + COMPACT_STEP - COMPACT_HEIGHT) / COMPACT_STEP));
        if (entries.size() > capacity) capacity = Math.max(1, Math.min(MAX_ROWS, (available - MORE) / COMPACT_STEP));
        int count = Math.min(entries.size(), capacity), hidden = entries.size() - count;
        String more = HudStyle.tr(c, "Ещё ", "+ ") + hidden + ("ru".equals(c.language) ? "" : " more");
        int moreWidth = HudStyle.labelWidth(more) + 12;
        if (hidden > 0) width = Math.max(width, moreWidth);
        long now = System.nanoTime();
        var screen = net.minecraft.client.Minecraft.getInstance().gui.screen();
        boolean animate = c.animations && !(screen instanceof ru.bloodhelper.client.gui.HudEditorScreen)
                && !(screen instanceof net.minecraft.client.gui.screens.ChatScreen);
        int targetHeight = count * COMPACT_STEP - (COMPACT_STEP - COMPACT_HEIGHT) + (hidden > 0 ? MORE + 3 : 0);
        int height = (int)Math.round(motion.value("compact.height", targetHeight, now, animate, RenderQuality.animationMillis(140)));
        HudRenderer.begin(g, "cooldowns", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            g.enableScissor(0, 0, width, height);
            for (int i = 0; i < count; i++) {
                var entry = entries.get(i);
                int pillWidth = compactWidth(entry), x = alignedX(width, pillWidth, alignment);
                int y = (int)Math.round(motion.value("compact.row." + entry.group(), i * COMPACT_STEP, now, animate, RenderQuality.animationMillis(140)));
                if (settings.background) HudStyle.surface(g, x, y, pillWidth, COMPACT_HEIGHT, 6, c);
                if (entry.known() && !entry.item().isEmpty()) g.item(entry.item(), x + 3, y + 3);
                else UiIcons.draw(g, "clock", x + 4, y + 4, 14, HudStyle.MUTED);
                HudStyle.strong(g, time(entry.seconds()), x + COMPACT_TEXT_X, y + 6, HudStyle.TEXT, settings.shadow);
            }
            if (hidden > 0) {
                int x = alignedX(width, moreWidth, alignment), y = count * COMPACT_STEP;
                if (settings.background) HudStyle.surface(g, x, y, moreWidth, MORE, 5, c);
                HudStyle.label(g, more, x + 6, y + 3, HudStyle.MUTED, settings.shadow);
            }
        } finally {
            g.disableScissor();
            g.pose().popMatrix();
        }
    }

    private static int compactWidth(CooldownTracker.Entry entry) {
        return COMPACT_TEXT_X + HudStyle.strongWidth(time(entry.seconds())) + 6;
    }
    private static int alignedX(int width, int rowWidth, String alignment) {
        return "RIGHT".equals(alignment) ? width - rowWidth : "CENTER".equals(alignment) ? (width - rowWidth) / 2 : 0;
    }

    private static String label(CooldownTracker.Entry entry) {
        if (entry.label() != null && !entry.label().isBlank()) return entry.label();
        return entry.group() == null ? HudStyle.tr("Перезарядка", "Cooldown") : entry.group().getPath().replace('_', ' ');
    }

    private static void clock(GuiGraphicsExtractor g, int x, int y, int color) {
        UiIcons.draw(g, "clock", x - 1, y - 1, 12, color);
    }

    private static String time(double seconds) {
        return Double.isFinite(seconds) ? String.format(Locale.ROOT, "%.1f", Math.max(0, seconds)) + HudStyle.tr("с", "s") : "—";
    }
}
