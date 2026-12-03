package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.DropGuardSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Selects visible item identities without touching inventory; saved percentages override legendary presets. */
public final class HandItemScaleScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 21, "");
    private boolean inventory;
    private static final int ROW_HEIGHT = 79;
    private List<Row> cachedRows;
    private int refreshTicks;
    private final List<Knob> knobs = new ArrayList<>();
    private Knob dragging;
    private record Row(DropGuardSettings.Entry entry, ItemStack icon) {}
    private record Knob(String key, int x, int width, int top, int bottom) {}
    public HandItemScaleScreen(Screen parent) {
        super(parent, "Item size");
        search.setMaxLength(80); search.setTextSize(11); search.setResponder(value -> { finishDrag(); scroll = 0; });
    }
    @Override protected int preferredPanelHeight() { return listPanelHeight(136, rows().size(), ROW_HEIGHT, 74); }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Размер предметов · выбор и проценты", "Item size · selection and percentages"), mx, my);
        int tabWidth = Math.max(65, Math.min(150, (panelWidth - 38) / 3));
        button(g, left + 14, bodyTop, tabWidth, tr("Выбранные", "Selected"), mx, my, () -> tab(false));
        button(g, left + 20 + tabWidth, bodyTop, tabWidth, tr("Инвентарь", "Inventory"), mx, my, () -> tab(true));
        button(g, left + panelWidth - tabWidth - 14, bodyTop, tabWidth, tr("Предмет в руке +", "Add held item"), mx, my,
                () -> { if (minecraft.player != null) LegendarySizeModule.addSelected(minecraft.player.getMainHandItem()); tab(false); });
        UiDraw.outline(g, left + 14 + (inventory ? tabWidth + 6 : 0), bodyTop, tabWidth, 21, 6, ThemeColors.accent());
        bodyTop += 27;
        UiDraw.rounded(g, left + 14, bodyTop, panelWidth - 28, 23, 6, ThemeColors.surface(0xFF27272E));
        search.setX(left + 21); search.setY(bodyTop + 1); search.setWidth(panelWidth - 42); search.setHeight(21);
        search.setHint(tr("Поиск по названию или ID", "Search name or item ID")); search.render(g, mx, my, delta);
        bodyTop += 30; knobs.clear();
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        List<Row> rows = rows().stream().filter(r -> query.isEmpty() || r.entry.name.toLowerCase(Locale.ROOT).contains(query) || r.entry.itemId.contains(query)).toList();
        scrollbar(g, Math.max(50, rows.size() * ROW_HEIGHT));
        var settings = BloodHelperClient.config().legendarySize;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (rows.isEmpty()) {
                int y = bodyTop + 8;
                String message = minecraft.player == null ? tr("Откройте мир, чтобы выбрать предметы из инвентаря.", "Join a world to select inventory items.")
                        : tr("Добавьте предмет из вкладки «Инвентарь» или предмет в руке.", "Add an item from Inventory or your held item.");
                for (String line : wrap(message, panelWidth - 40)) { text(g, line, left + 20, y, MUTED); y += 15; }
            }
            for (int i = Math.max(0, scroll / ROW_HEIGHT); i < rows.size(); i++) {
                int y = bodyTop + i * ROW_HEIGHT - scroll; if (y >= bodyBottom) break;
                Row row = rows.get(i); var selected = settings.selected(row.entry.key());
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, ROW_HEIGHT - 5, 7, ThemeColors.surface(0xB026262D));
                g.item(row.icon, left + 23, y + 9);
                text(g, CustomFont.regular().ellipsize(row.entry.name, 11, panelWidth - 170), left + 47, y + 7, TEXT);
                if (selected != null) {
                    int x = left + 49, width = Math.max(25, panelWidth - 139);
                    int percent = selected.percent;
                    float fraction = (Math.clamp(percent, 10, 500) - 10) / 490f;
                    if (y >= bodyTop && y + 49 <= bodyBottom) button(g, left + 47, y + 25, Math.min(185, panelWidth - 135),
                            selected.handEnabled ? tr("Масштаб включён", "Scale enabled") : tr("Масштаб выключен", "Scale disabled"), mx, my, () -> {
                                finishDrag(); selected.handEnabled = !selected.handEnabled; BloodHelperClient.saveConfig();
                            });
                    UiDraw.rounded(g, x, y + 59, width, 3, 1, ThemeColors.surface(0xFF55555F));
                    UiDraw.rounded(g, x, y + 59, Math.round(width * fraction), 3, 1, ThemeColors.accent());
                    UiDraw.rounded(g, x + Math.round(width * fraction) - 4, y + 56, 8, 9, 4, TEXT);
                    text(g, percent + "%", left + panelWidth - 72, y + 54, TEXT);
                    knobs.add(new Knob(row.entry.key(), x, width, Math.max(bodyTop, y + 51), Math.min(bodyBottom, y + 72)));
                } else {
                    CustomFont.regular().draw(g, CustomFont.regular().ellipsize(row.entry.itemId, 9, panelWidth - 75), left + 47, y + 29, 9, MUTED);
                }
                if (y >= bodyTop && y + 28 <= bodyBottom) button(g, left + panelWidth - 103, y + 3, 80,
                        selected == null ? tr("Выбрать", "Select") : tr("Убрать", "Remove"), mx, my, () -> {
                            finishDrag();
                            if (selected == null) LegendarySizeModule.addSelected(row.icon);
                            else { settings.selectedItems.removeIf(e -> e.item.key().equals(row.entry.key())); BloodHelperClient.saveConfig(); }
                            cachedRows = null;
                        });
            }
        } finally { g.disableScissor(); }
        footer(g, settings.enabled ? tr("10–500% · масштаб предметов в руках", "10–500% · held item scale")
                : tr("Модуль выключен · включите «Размер предметов» в меню", "Module off · enable Item size in the menu"));
    }
    private void tab(boolean value) { finishDrag(); inventory = value; scroll = 0; cachedRows = null; }
    @Override public void tick() { if (++refreshTicks >= 10) { refreshTicks = 0; cachedRows = null; } }
    private List<Row> rows() { if (cachedRows == null) cachedRows = collectRows(); return cachedRows; }
    private List<Row> collectRows() {
        var current = new LinkedHashMap<String, Row>();
        if (minecraft != null && minecraft.player != null) {
            var items = minecraft.player.getInventory();
            for (int slot = 0; slot < items.getContainerSize(); slot++) {
                ItemStack stack = items.getItem(slot);
                if (!stack.isEmpty()) {
                    var entry = DropGuardModule.capture(stack);
                    current.putIfAbsent(entry.key(), new Row(entry, stack.copy()));
                }
            }
        }
        if (inventory) return current.values().stream().filter(row -> LegendarySizeModule.canScale(row.icon)).toList();
        var result = new ArrayList<Row>();
        for (var selected : BloodHelperClient.config().legendarySize.selectedItems) {
            var e = selected.item; var actual = current.get(e.key());
            if (actual != null && !LegendarySizeModule.canScale(actual.icon)) continue;
            var id = Identifier.tryParse(e.itemId);
            var fallback = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            result.add(actual == null ? new Row(e, fallback) : new Row(e, actual.icon));
        }
        return result;
    }
    private void change(double x) {
        if (dragging == null) return;
        var selected = BloodHelperClient.config().legendarySize.selected(dragging.key);
        if (selected != null) {
            int percent = (int)Math.round(10 + 490 * Math.clamp((x - dragging.x) / dragging.width, 0, 1));
            selected.percent = percent;
        }
    }
    private void finishDrag() { if (dragging != null) { dragging = null; BloodHelperClient.saveConfig(); } }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) {
        if (search.mouseClicked(e, doubled)) return true;
        if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) for (Knob knob : knobs) if (e.x() >= knob.x - 5 && e.x() <= knob.x + knob.width + 5 && e.y() >= knob.top && e.y() < knob.bottom) {
            dragging = knob; change(e.x()); return true;
        }
        return super.panelMouseClicked(e, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) { change(e.x()); return true; }
        return search.mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) {
        if (dragging != null) { finishDrag(); return true; }
        return search.mouseReleased(e) || super.panelMouseReleased(e);
    }
    @Override public void removed() { finishDrag(); }
    @Override public boolean keyPressed(KeyEvent e) { return search.keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return search.charTyped(e) || super.charTyped(e); }
}
