package ru.bloodhelper.client.hud;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;

/** PvP cooldown presentation; timing remains owned by CooldownTracker. */
public final class PvpWidget {
    private PvpWidget() {}
    public static void render(GuiGraphicsExtractor g, CooldownTracker.Entry entry, ClientConfig c) {
        var settings = c.pvp;
        String timer = Double.isFinite(entry.seconds())
                ? String.format(Locale.ROOT, "%.1f", Math.max(0, entry.seconds())) + HudStyle.tr(c, "с", "s") : "—";
        int timerWidth = HudStyle.strongWidth(timer);
        int width = c.hudTitle("pvp") ? Math.max(86, 25 + HudStyle.strongWidth("PvP") + 12 + timerWidth + 8)
                : Math.max(46, timerWidth + 14);
        int textY = c.hudTitle("pvp") ? 6 : 2;
        int height = (c.hudTitle("pvp") ? 21 : 16) + (settings.showProgress ? 4 : 0);
        HudRenderer.begin(g, "pvp", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (c.background && settings.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("pvp")) {
                UiIcons.draw(g, "swords", 4, 4, 13, HudStyle.MUTED);
                HudStyle.separator(g, 19, 0, 21);
                HudStyle.strong(g, "PvP", 25, 6, HudStyle.TEXT, settings.shadow);
            }
            HudStyle.strong(g, timer, c.hudTitle("pvp") ? width - 8 - timerWidth : (width - timerWidth) / 2, textY, HudStyle.MUTED, settings.shadow);
            if (settings.showProgress) HudStyle.progress(g, "pvp", 7, height - 5, width - 14, entry.remaining(), c.accent);
        } finally { g.pose().popMatrix(); }
    }
}
