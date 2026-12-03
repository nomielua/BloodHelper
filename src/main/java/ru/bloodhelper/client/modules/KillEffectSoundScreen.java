package ru.bloodhelper.client.modules;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Only visible rows are drawn; audio gains change live, profiles are saved on release. */
public final class KillEffectSoundScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 21, "");
    private List<KillEffectSoundCatalog.Entry> filtered = KillEffectSoundCatalog.entries();
    private final List<Knob> knobs = new ArrayList<>();
    private Knob dragging;
    private record Knob(String id, int x, int y, int width, int top, int bottom) {}
    public KillEffectSoundScreen(Screen parent) {
        super(parent, "Kill effects");
        search.setMaxLength(80); search.setTextSize(11);
        search.setResponder(value -> {
            String query = value.strip().toLowerCase(Locale.ROOT);
            filtered = KillEffectSoundCatalog.entries().stream().filter(e -> e.matches(query)).toList(); scroll = 0;
        });
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Килл-эффекты · по отдельности", "Kill effects · individual volume"), mx, my);
        UiDraw.rounded(g, left + 14, bodyTop, panelWidth - 28, 23, 6, ThemeColors.surface(0xFF27272E));
        search.setX(left + 21); search.setY(bodyTop + 1); search.setWidth(panelWidth - 42);
        search.setHint(tr("Поиск эффекта", "Search effect")); search.render(g, mx, my, delta);
        bodyTop += 31; knobs.clear(); scrollbar(g, filtered.size() * 34);
        var settings = BloodHelperClient.config().legendarySounds;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            for (int i = Math.max(0, scroll / 34); i < filtered.size(); i++) {
                int y = bodyTop + i * 34 - scroll; if (y >= bodyBottom) break;
                var effect = filtered.get(i); double gain = settings.killEffectVolume(effect.id());
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, 29, 6, ThemeColors.surface(0xB026262D));
                text(g, CustomFont.regular().ellipsize(tr(effect.ru(), effect.en()), 11, panelWidth * .47f - 24), left + 23, y + 9, TEXT);
                int x = left + (int)(panelWidth * .51), width = Math.max(20, left + panelWidth - 70 - x);
                UiDraw.rounded(g, x, y + 13, width, 3, 1, ThemeColors.surface(0xFF55555F));
                UiDraw.rounded(g, x, y + 13, (int)Math.round(width * gain), 3, 1, ThemeColors.accent());
                UiDraw.rounded(g, x + (int)Math.round(width * gain) - 4, y + 10, 8, 9, 4, ThemeColors.text(TEXT));
                text(g, Math.round(gain * 100) + "%", left + panelWidth - 59, y + 9, TEXT);
                knobs.add(new Knob(effect.id(), x, y, width, Math.max(y, bodyTop), Math.min(y + 29, bodyBottom)));
            }
            if (filtered.isEmpty()) text(g, tr("Ничего не найдено", "No matches"), left + 20, bodyTop + 12, MUTED);
        } finally { g.disableScissor(); }
        footer(g, tr("НЛО делят старый звук: действует меньший уровень · 0% — без звука", "UFOs share a legacy sound: the lower level wins · 0% mutes"));
    }
    private void change(double x) {
        if (dragging == null) return;
        var p = BloodHelperClient.config().legendarySounds;
        p.killEffectsMode = "SELECTED";
        p.killEffects.put(dragging.id(), Math.clamp((x - dragging.x()) / dragging.width(), 0, 1));
        LegendarySoundVolume.settingsChanged();
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) {
        if (search.mouseClicked(e, doubled)) return true;
        if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) for (Knob knob : knobs) if (e.x() >= knob.x() - 5 && e.x() <= knob.x() + knob.width() + 5 && e.y() >= knob.top() && e.y() < knob.bottom()) {
            dragging = knob; change(e.x()); return true;
        }
        return super.panelMouseClicked(e, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) { change(e.x()); return true; }
        return search.mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) {
        if (dragging != null) { dragging = null; BloodHelperClient.saveConfig(); return true; }
        return search.mouseReleased(e) || super.panelMouseReleased(e);
    }
    @Override public void removed() { if (dragging != null) { dragging = null; BloodHelperClient.saveConfig(); } }
    @Override public boolean keyPressed(KeyEvent e) { return search.keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return search.charTyped(e) || super.charTyped(e); }
}
