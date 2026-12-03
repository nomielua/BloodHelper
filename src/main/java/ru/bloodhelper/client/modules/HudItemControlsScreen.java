package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.config.HudItemControlsSettings;
import ru.bloodhelper.client.config.HudItemControlsSettings.Placement;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Dedicated, scrollable controls with independent opt-ins and normalized window anchors. */
public final class HudItemControlsScreen extends ModuleDetailScreen {
    public enum Page { HOTBAR, TOTEM, SCOREBOARD, HEALTH, TITLES, ACTIONBAR }
    private Page page;
    private int slot, rowY, mouseX, mouseY;
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private record Slider(int x, int y, int width, double min, double max, double step, DoubleConsumer update) { }
    public HudItemControlsScreen(Screen parent) { this(parent, Page.HOTBAR); }
    public HudItemControlsScreen(Screen parent, Page page) { super(parent, "HUD controls"); this.page = page; }
    @Override protected int preferredPanelWidth() { return 620; }
    @Override protected int preferredPanelHeight() { return 465; }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("HUD · расположение и внешний вид", "HUD · placement and appearance"), mx, my);
        mouseX = mx; mouseY = my; sliders.clear();
        int tabWidth = Math.max(1, (panelWidth - 34) / 6);
        String[] names = {tr("Хотбар", "Hotbar"), tr("Тотем", "Totem"), tr("Табло", "Scoreboard"), tr("Здоровье", "Health"), tr("Заголовки", "Titles"), "Actionbar"};
        for (var p : Page.values()) {
            int x = left + 14 + p.ordinal() * tabWidth;
            button(g, x, bodyTop, tabWidth - 3, names[p.ordinal()], mx, my, () -> { finishDrag(); page = p; scroll = 0; });
            if (p == page) UiDraw.outline(g, x, bodyTop, tabWidth - 3, 21, 6, ThemeColors.accent());
        }
        bodyTop += 31;
        // Edit stored preferences; restricted render views contain detached settings.
        var s = ConfigStore.get().hudItemControls;
        int rows = switch (page) { case HOTBAR -> 15; case TOTEM -> 7; case SCOREBOARD -> 10; case HEALTH -> 7; default -> 5; };
        scrollbar(g, rows * 31 + 10);
        rowY = bodyTop - scroll;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            switch (page) {
                case HOTBAR -> hotbar(g, s.hotbar);
                case TOTEM -> {
                    placement(g, s.totem);
                    slider(g, tr("Длительность, секунды", "Duration, seconds"), () -> s.totem.durationTicks / 20., .25, 6, .05, v -> s.totem.durationTicks = (int)Math.round(v * 20));
                    action(g, tr("Локальный предпросмотр", "Local preview"), tr("Показать тотем", "Show totem"), () -> {
                        if (minecraft.player != null) { minecraft.gui.setScreen(null); minecraft.player.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING)); }
                    });
                }
                case SCOREBOARD -> {
                    placement(g, s.scoreboard);
                    slider(g, tr("Непрозрачность фона", "Background opacity"), () -> s.scoreboard.backgroundOpacity * 100, 0, 100, 1, v -> s.scoreboard.backgroundOpacity = v / 100);
                    slider(g, tr("Отступ между строками", "Line spacing"), () -> s.scoreboard.lineSpacing, 0, 12, 1, v -> s.scoreboard.lineSpacing = (int)v);
                    color(g, () -> s.scoreboard.backgroundColor, v -> s.scoreboard.backgroundColor = (int)v);
                }
                case HEALTH -> {
                    placement(g, s.health);
                    action(g, tr("Вид панели", "Display style"), switch (s.health.style) { case HEARTS -> tr("Сердца", "Hearts"); case BAR -> tr("Полоска", "Bar"); case NUMBER -> tr("Число", "Number"); },
                            () -> { var values = HudItemControlsSettings.HealthStyle.values(); s.health.style = values[(s.health.style.ordinal() + 1) % values.length]; save(); });
                    toggle(g, tr("Заменить ванильные сердца", "Replace vanilla hearts"), () -> s.health.replaceVanilla, () -> s.health.replaceVanilla = !s.health.replaceVanilla);
                }
                case TITLES -> placement(g, s.titles);
                case ACTIONBAR -> placement(g, s.actionbar);
            }
        } finally { g.disableScissor(); }
        footer(g, tr("Изменения сохраняются сразу · X/Y в процентах окна · здоровье с золотым поглощением", "Saved immediately · X/Y as window percentages · health includes golden absorption"));
    }
    private void placement(GuiGraphicsExtractor g, Placement p) {
        toggle(g, tr("Включить настройку", "Enable customization"), () -> p.enabled, () -> p.enabled = !p.enabled);
        slider(g, tr("Размер, %", "Scale, %"), () -> p.scale * 100, 25, 300, 5, v -> p.scale = v / 100);
        slider(g, tr("Положение X, %", "Position X, %"), () -> p.x * 100, 0, 100, 1, v -> p.x = v / 100);
        slider(g, tr("Положение Y, %", "Position Y, %"), () -> p.y * 100, 0, 100, 1, v -> p.y = v / 100);
        action(g, tr("Быстрое расположение", "Placement preset"), tr("Центр / ниже", "Center / lower"), () -> { p.x = .5; p.y = p.y < .7 ? .8 : .5; save(); });
    }
    private void hotbar(GuiGraphicsExtractor g, HudItemControlsSettings.Hotbar h) {
        toggle(g, tr("Цветовые метки", "Colored markers"), () -> h.markersEnabled, () -> h.markersEnabled = !h.markersEnabled);
        int y = rowY; rowY += 31;
        if (visible(y)) {
            int w = Math.max(1, (panelWidth - 40) / 9);
            for (int i = 0; i < 9; i++) {
                int index = i, x = left + 16 + i * w;
                button(g, x, y, w - 4, Integer.toString(i + 1), mouseX, mouseY, () -> { slot = index; finishDrag(); });
                g.fill(x + 3, y + 18, x + w - 7, y + 21, 0xFF000000 | h.colors[i]);
                if (slot == i) UiDraw.outline(g, x, y, w - 4, 21, 5, ThemeColors.accent());
            }
        }
        toggle(g, tr("Метка выбранного слота", "Selected slot marker"), () -> h.marked[slot], () -> h.marked[slot] = !h.marked[slot]);
        color(g, () -> h.colors[slot], v -> h.colors[slot] = (int)v);
        slider(g, tr("Непрозрачность меток, %", "Marker opacity, %"), () -> h.markerOpacity * 100, 0, 100, 1, v -> h.markerOpacity = v / 100);
        action(g, tr("Положение меток", "Marker position"), edge(h.markerEdge), () -> { h.markerEdge = opposite(h.markerEdge); save(); });
        toggle(g, tr("Названия назначенных клавиш", "Actual assigned keys"), () -> h.keysEnabled, () -> h.keysEnabled = !h.keysEnabled);
        slider(g, tr("Размер подписей, %", "Key label size, %"), () -> h.keyScale * 100, 35, 150, 5, v -> h.keyScale = v / 100);
        slider(g, tr("Непрозрачность подписей, %", "Key label opacity, %"), () -> h.keyOpacity * 100, 0, 100, 1, v -> h.keyOpacity = v / 100);
        action(g, tr("Положение подписей", "Key label position"), edge(h.keyEdge), () -> { h.keyEdge = opposite(h.keyEdge); save(); });
        slider(g, tr("Сдвиг подписей по Y", "Key label Y offset"), () -> h.keyOffset, -20, 20, 1, v -> h.keyOffset = (int)v);
        action(g, tr("Вернуть цвета всех слотов", "Restore all slot colors"), tr("Сбросить цвета", "Reset colors"), () -> { h.colors = new HudItemControlsSettings.Hotbar().colors; save(); });
    }
    private static HudItemControlsSettings.Edge opposite(HudItemControlsSettings.Edge edge) { return edge == HudItemControlsSettings.Edge.TOP ? HudItemControlsSettings.Edge.BOTTOM : HudItemControlsSettings.Edge.TOP; }
    private static String edge(HudItemControlsSettings.Edge edge) { return edge == HudItemControlsSettings.Edge.TOP ? tr("Сверху", "Top") : tr("Снизу", "Bottom"); }
    private void color(GuiGraphicsExtractor g, DoubleSupplier value, DoubleConsumer update) {
        String[] labels = {tr("Красный", "Red"), tr("Зелёный", "Green"), tr("Синий", "Blue")};
        for (int i = 0; i < 3; i++) { int shift = (2 - i) * 8;
            slider(g, labels[i], () -> ((int)value.getAsDouble() >> shift) & 255, 0, 255, 1,
                    v -> update.accept(((int)value.getAsDouble() & ~(255 << shift)) | ((int)v << shift)));
        }
    }
    private boolean visible(int y) { return y >= bodyTop && y + 26 <= bodyBottom; }
    private void toggle(GuiGraphicsExtractor g, String label, BooleanSupplier value, Runnable change) {
        action(g, label, value.getAsBoolean() ? tr("Включено", "Enabled") : tr("Выключено", "Disabled"), () -> { change.run(); save(); });
    }
    private void action(GuiGraphicsExtractor g, String label, String value, Runnable action) {
        int y = rowY; rowY += 31;
        if (!visible(y)) return;
        text(g, CustomFont.regular().ellipsize(label, 11, Math.max(30, panelWidth - 205)), left + 17, y + 6, TEXT);
        button(g, left + panelWidth - 176, y + 1, 155, value, mouseX, mouseY, action);
    }
    private void slider(GuiGraphicsExtractor g, String label, DoubleSupplier value, double min, double max, double step, DoubleConsumer change) {
        int y = rowY; rowY += 31;
        if (!visible(y)) return;
        int width = Math.max(40, Math.min(210, panelWidth / 3)), x = left + panelWidth - width - 65;
        text(g, CustomFont.regular().ellipsize(label, 11, Math.max(30, x - left - 32)), left + 17, y + 6, TEXT);
        double v = Math.clamp(value.getAsDouble(), min, max), fraction = (v - min) / (max - min);
        UiDraw.rounded(g, x, y + 13, width, 3, 1, ThemeColors.surface(0xFF55555F));
        UiDraw.rounded(g, x, y + 13, (int)Math.round(width * fraction), 3, 1, ThemeColors.accent());
        UiDraw.rounded(g, x + (int)Math.round(width * fraction) - 4, y + 9, 8, 11, 4, TEXT);
        String formatted = step < 1 ? String.format(java.util.Locale.ROOT, "%.2f", v) : Integer.toString((int)Math.round(v));
        text(g, formatted, x + width + 10, y + 6, MUTED);
        sliders.add(new Slider(x, y + 2, width, min, max, step, change));
    }
    private void change(double x) { if (dragging != null) { var s = dragging; double v = s.min + Math.clamp((x - s.x) / s.width, 0, 1) * (s.max - s.min); s.update.accept(Math.clamp(Math.round(v / s.step) * s.step, s.min, s.max)); } }
    private void finishDrag() { if (dragging != null) { dragging = null; save(); } }
    private static void save() { ConfigStore.get().hudItemControls.sanitize(); BloodHelperClient.saveConfig(); }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) {
        if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) for (var s : sliders) if (e.x() >= s.x - 5 && e.x() <= s.x + s.width + 5 && e.y() >= s.y && e.y() < s.y + 23) { dragging = s; change(e.x()); return true; }
        return super.panelMouseClicked(e, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) { if (dragging != null) { change(e.x()); return true; } return super.panelMouseDragged(e, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) { if (dragging != null) { finishDrag(); return true; } return super.panelMouseReleased(e); }
    @Override public void removed() { finishDrag(); }
}
