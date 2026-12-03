package ru.bloodhelper.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.modules.SizeTimerModule;
import ru.bloodhelper.client.modules.SizeTimerState;

/** Draggable local status with an explicit estimate, never a label over an entity. */
public final class SizeTimerWidget {
    private SizeTimerWidget() {}
    public static void render(GuiGraphicsExtractor g, ClientConfig config, boolean preview) {
        var state = preview ? new SizeTimerState.Snapshot(SizeTimerState.Size.ENLARGED, 18, .6f, true, false)
                : SizeTimerModule.snapshot();
        if (state == null) return;
        var settings = config.sizeTimer;
        String name = state.size() == SizeTimerState.Size.ENLARGED
                ? HudStyle.tr(config, "Ты увеличен", "You are enlarged") : HudStyle.tr(config, "Ты уменьшен", "You are reduced");
        String time = Double.isFinite(state.seconds()) ? "≈ " + (int)Math.ceil(state.seconds()) + HudStyle.tr(config, " с", " s") : "—";
        String detail = state.overdue() ? HudStyle.tr(config, "Ожидаю обычный размер", "Waiting for normal size")
                : !state.estimated() ? HudStyle.tr(config, "Начало эффекта неизвестно", "Effect start is unknown")
                : HudStyle.tr(config, "До обычного размера", "Until normal size");
        int width = Math.max(180, 36 + HudStyle.strongWidth(name) + HudStyle.strongWidth(time));
        int height = config.hudTitle("sizeTimer") ? 42 : 25;
        HudRenderer.begin(g, "sizeTimer", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (config.background && settings.background) HudStyle.panel(g, width, height, config);
            UiIcons.draw(g, "clock", 6, 6, 12, config.accent);
            HudStyle.strong(g, name, 24, 5, HudStyle.TEXT, settings.shadow);
            HudStyle.strong(g, time, width - 8 - HudStyle.strongWidth(time), 5, HudStyle.MUTED, settings.shadow);
            if (config.hudTitle("sizeTimer")) HudStyle.label(g, detail, 24, 22, HudStyle.MUTED, settings.shadow);
            if (settings.showProgress && state.estimated() && !state.overdue())
                HudStyle.progress(g, "sizeTimer", 8, height - 4, width - 16, state.remaining(), config.accent);
        } finally { g.pose().popMatrix(); }
    }
}
