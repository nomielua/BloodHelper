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

/** Selects copies of visible local inventory items; never moves or modifies the inventory. */
public final class DropGuardScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 21, "");
    private boolean inventory;
    private List<Row> cachedRows;
    private int refreshTicks;
    private record Row(DropGuardSettings.Entry entry, ItemStack icon) {}
    @Override protected int preferredPanelWidth() { return 520; }
    @Override protected int preferredPanelHeight() { return listPanelHeight(105, rows().size(), 42, 64); }
    public DropGuardScreen(Screen parent) {
        super(parent, "Drop Guard");
        search.setMaxLength(80); search.setTextSize(11); search.setResponder(value -> scroll = 0);
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Drop Guard · защищённые предметы", "Drop Guard · protected items"), mx, my);
        int tabWidth = Math.max(65, Math.min(140, (panelWidth - 38) / 3));
        button(g, left + 14, bodyTop, tabWidth, tr("Защищённые", "Protected"), mx, my, () -> { inventory = false; scroll = 0; cachedRows = null; });
        button(g, left + 20 + tabWidth, bodyTop, tabWidth, tr("Инвентарь", "Inventory"), mx, my, () -> { inventory = true; scroll = 0; cachedRows = null; });
        button(g, left + panelWidth - tabWidth - 14, bodyTop, tabWidth, tr("Предмет в руке +", "Add held item"), mx, my,
                () -> { if (minecraft.player != null) DropGuardModule.add(minecraft.player.getMainHandItem()); cachedRows = null; });
        UiDraw.outline(g, left + 14 + (inventory ? tabWidth + 6 : 0), bodyTop, tabWidth, 21, 6, ThemeColors.accent());
        bodyTop += 27;
        UiDraw.rounded(g, left + 14, bodyTop, panelWidth - 28, 23, 6, ThemeColors.surface(0xFF27272E));
        search.setX(left + 21); search.setY(bodyTop + 1); search.setWidth(panelWidth - 42); search.setHeight(21);
        search.setHint(tr("Поиск по названию или ID", "Search name or item ID"));
        search.render(g, mx, my, delta);
        bodyTop += 30;
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        List<Row> rows = rows().stream().filter(r -> query.isEmpty() || r.entry.name.toLowerCase(Locale.ROOT).contains(query)
                || r.entry.itemId.contains(query)).toList();
        scrollbar(g, Math.max(36, rows.size() * 42));
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (rows.isEmpty()) {
                String line = inventory && minecraft.player == null ? tr("Откройте мир, чтобы выбрать предметы.", "Join a world to select inventory items.")
                        : tr("Предметов нет. Добавьте предмет в руке или из инвентаря.", "No items. Add your held item or select one from inventory.");
                int y = bodyTop + 8;
                for (String wrapped : wrap(line, panelWidth - 40)) { text(g, wrapped, left + 20, y, MUTED); y += 15; }
            }
            for (int index = 0; index < rows.size(); index++) {
                Row row = rows.get(index);
                int y = bodyTop + index * 42 - scroll;
                if (y + 38 <= bodyTop || y >= bodyBottom) continue;
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, 38, 7, ThemeColors.surface(0xB026262D));
                g.item(row.icon, left + 23, y + 10);
                int textWidth = Math.max(20, panelWidth - 166);
                text(g, CustomFont.regular().ellipsize(row.entry.name, 11, textWidth), left + 47, y + 6, TEXT);
                String detail = row.entry.itemId + (row.entry.customName.isEmpty() && row.entry.customModel.isEmpty()
                        ? "" : tr(" · свой вариант", " · custom variant"));
                CustomFont.regular().draw(g, CustomFont.regular().ellipsize(detail, 9, textWidth), left + 47, y + 22, 9, MUTED);
                if (y >= bodyTop && y + 32 <= bodyBottom) {
                    boolean protectedItem = BloodHelperClient.config().dropGuard.protectedItems.stream().anyMatch(e -> e.key().equals(row.entry.key()));
                    button(g, left + panelWidth - 103, y + 8, 80,
                            inventory ? protectedItem ? tr("Добавлено", "Protected") : tr("Защитить", "Protect") : tr("Убрать", "Remove"), mx, my, () -> {
                                if (inventory) { DropGuardModule.add(row.icon); cachedRows = null; }
                                else { BloodHelperClient.config().dropGuard.protectedItems.removeIf(e -> e.key().equals(row.entry.key()));
                                    DropGuardModule.reset(); BloodHelperClient.saveConfig(); cachedRows = null; }
                            });
                }
            }
        } finally { g.disableScissor(); }
        footer(g, tr("Повторное нажатие за 2 с · удержание не подтверждает · ", "Press again within 2s · holding never confirms · ")
                + BloodHelperClient.config().dropGuard.protectedItems.size() + "/" + DropGuardSettings.MAX_ITEMS);
    }
    @Override public void tick() { if (++refreshTicks >= 10) { refreshTicks = 0; cachedRows = null; } }
    private List<Row> rows() {
        if (cachedRows == null) cachedRows = collectRows();
        return cachedRows;
    }
    private List<Row> collectRows() {
        var current = new LinkedHashMap<String, Row>();
        if (minecraft.player != null) {
            var items = minecraft.player.getInventory();
            for (int slot = 0; slot < items.getContainerSize(); slot++) {
                ItemStack stack = items.getItem(slot);
                if (!stack.isEmpty()) { var entry = DropGuardModule.capture(stack); current.putIfAbsent(entry.key(), new Row(entry, stack.copy())); }
            }
        }
        if (inventory) return new ArrayList<>(current.values());
        var rows = new ArrayList<Row>();
        for (var entry : BloodHelperClient.config().dropGuard.protectedItems) {
            Row actual = current.get(entry.key());
            var id = Identifier.tryParse(entry.itemId);
            ItemStack fallback = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            rows.add(actual == null ? new Row(entry, fallback) : new Row(entry, actual.icon));
        }
        return rows;
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) { return search.mouseClicked(e, doubled) || super.panelMouseClicked(e, doubled); }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) { return search.mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) { return search.mouseReleased(e) || super.panelMouseReleased(e); }
    @Override public boolean keyPressed(KeyEvent e) { return search.keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return search.charTyped(e) || super.charTyped(e); }
}
