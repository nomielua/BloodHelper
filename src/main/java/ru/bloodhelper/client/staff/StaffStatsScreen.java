package ru.bloodhelper.client.staff;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.Comparator;
import java.util.Map;

/** Separate staff menu showing local time spent in each detected mode. */
public final class StaffStatsScreen extends Screen {
    private final Screen parent;
    public StaffStatsScreen(Screen parent) { super(Component.literal("StaffHelper — статистика режимов")); this.parent = parent; }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        int left = width / 2 - 190, top = 40;
        g.fill(left, top, left + 380, top + 330, 0xEE17191E);
        g.drawString(font, "StaffHelper", left + 20, top + 18, 0xFFFFFFFF);
        g.drawString(font, "Наиграно по режимам", left + 20, top + 40, 0xFFB8BBC4);
        int y = top + 70;
        var entries = StaffModePlaytime.snapshot().entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.naturalOrder())).toList();
        if (entries.isEmpty()) g.drawString(font, "Данные появятся после игры на сервере", left + 20, y, 0xFF989BA2);
        for (var entry : entries) {
            if (y > top + 290) break;
            g.drawString(font, entry.getKey(), left + 20, y, 0xFFE0E1E4);
            g.drawString(font, format(entry.getValue()), left + 270, y, 0xFFCC171D);
            y += 22;
        }
        g.drawString(font, "Esc — назад", left + 20, top + 305, 0xFF989BA2);
        super.render(g, mouseX, mouseY, delta);
    }
    private static String format(long millis) {
        long minutes = millis / 60_000L;
        return (minutes / 60) + " ч " + (minutes % 60) + " мин";
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == 256) { minecraft.setScreen(parent); return true; }
        return super.keyPressed(event);
    }
}
