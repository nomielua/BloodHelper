package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.DroppedItemFilterSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiLanguage;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Complete item registry and potion variants, with a bounded visible row render. */
public final class DroppedItemFilterScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 21, "");
    private final List<Row> catalog = new ArrayList<>();
    private List<Row> filtered = List.of();
    private String query;
    private Object translations;
    private String catalogLanguage;
    private boolean selectedOnly;
    private java.util.Set<String> selectedKeys = java.util.Set.of();
    private void refreshSelection(){selectedKeys=settings().selected.stream().map(DroppedItemFilterSettings.Entry::key).collect(java.util.stream.Collectors.toSet());}
    private int buildIndex;
    private List<ItemStack> pending;
    private record Row(ItemStack icon, String itemId, String potionId, String name, String search) {
        String key() { return itemId + '\0' + potionId; }
    }
    public DroppedItemFilterScreen(Screen parent) {
        super(parent, "Dropped items");
        search.setMaxLength(100); search.setTextSize(11); search.setResponder(v -> { query = null; scroll = 0; });
    }
    @Override protected void init() { pending = null; translations = null; refreshSelection(); }
    @Override public void tick() {
        Object token = UiLanguage.cacheToken();
        if (pending == null || translations != token || !java.util.Objects.equals(catalogLanguage, BloodHelperClient.config().language)) {
            translations = token; catalogLanguage = BloodHelperClient.config().language; beginCatalog();
        }
        // Item names and translations are resolved on the game thread over multiple ticks.
        int before = buildIndex;
        int limit = Math.min(pending.size(), buildIndex + 96);
        for (; buildIndex < limit; buildIndex++) {
            ItemStack stack = pending.get(buildIndex);
            String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            var contents = stack.get(DataComponents.POTION_CONTENTS);
            String potion = contents == null ? "" : contents.potion().flatMap(h -> h.unwrapKey())
                    .map(k -> k.identifier().toString()).orElse("");
            String name = UiLanguage.text(stack.getHoverName());
            if (potion.isEmpty() && (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)))
                name += tr(" · все варианты", " · all variants");
            catalog.add(new Row(stack, item, potion, name, (name + " " + item + " " + potion).toLowerCase(Locale.ROOT)));
        }
        if (query == null || buildIndex != before) rebuild();
    }
    private void beginCatalog() {
        pending = new ArrayList<>(); catalog.clear(); buildIndex = 0; query = null;
        for (var item : BuiltInRegistries.ITEM) if (item != Items.AIR) pending.add(new ItemStack(item));
        for (var potion : BuiltInRegistries.POTION.listElements().toList())
            for (var item : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW))
                pending.add(PotionContents.createItemStack(item, potion));
    }
    private DroppedItemFilterSettings settings() { return BloodHelperClient.config().optimizer.droppedItems; }
    private boolean selected(Row row) { return selectedKeys.contains(row.key()); }
    private void rebuild() {
        query = search.getValue().strip().toLowerCase(Locale.ROOT);
        filtered = catalog.stream().filter(r -> (!selectedOnly || selected(r)) && (query.isEmpty() || r.search.contains(query))).toList();
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Убирать выбранные предметы на полу", "Hide selected dropped items"), mx, my);
        button(g, left + 14, bodyTop, 170, settings().enabled ? tr("Фильтр включён", "Filter enabled") : tr("Фильтр выключен", "Filter disabled"), mx, my,
                () -> { settings().enabled = !settings().enabled; BloodHelperClient.saveConfig(); });
        button(g, left + 192, bodyTop, 150, selectedOnly ? tr("Показать все", "Show all") : tr("Только выбранные", "Selected only"), mx, my,
                () -> { selectedOnly = !selectedOnly; query = null; scroll = 0; });
        button(g, left + panelWidth - 136, bodyTop, 122, tr("Очистить выбор", "Clear selection"), mx, my,
                () -> { settings().selected.clear(); refreshSelection(); BloodHelperClient.saveConfig(); query = null; });
        bodyTop += 29;
        UiDraw.rounded(g, left + 14, bodyTop, panelWidth - 28, 24, 6, ThemeColors.surface(0xFF27272E));
        search.setX(left + 21); search.setY(bodyTop + 2); search.setWidth(panelWidth - 42); search.setHeight(20);
        search.setHint(tr("Поиск по названию, ID или зелью", "Search name, item ID or potion")); search.render(g, mx, my, delta);
        bodyTop += 31;
        if (query == null) rebuild();
        scrollbar(g, filtered.size() * 35);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            for (int i = Math.max(0, scroll / 35); i < filtered.size(); i++) {
                int y = bodyTop + i * 35 - scroll; if (y >= bodyBottom) break;
                Row row = filtered.get(i); boolean selected = selected(row);
                g.item(row.icon, left + 22, y + 6);
                text(g, CustomFont.regular().ellipsize(row.name, 11, panelWidth - 164), left + 46, y + 3, TEXT);
                CustomFont.regular().draw(g, CustomFont.regular().ellipsize(row.potionId.isEmpty() ? row.itemId : row.potionId, 8, panelWidth - 164), left + 46, y + 18, 8, MUTED);
                if (y >= bodyTop && y + 27 <= bodyBottom) button(g, left + panelWidth - 110, y + 3, 89,
                        selected ? tr("Скрывается", "Hidden") : tr("Скрывать", "Hide"), mx, my, () -> {
                            if (selected) settings().selected.removeIf(e -> e.key().equals(row.key()));
                            else if (settings().selected.size() < DroppedItemFilterSettings.MAX_ENTRIES)
                                settings().selected.add(new DroppedItemFilterSettings.Entry(row.itemId, row.potionId));
                            refreshSelection(); BloodHelperClient.saveConfig(); query = null;
                        });
            }
        } finally { g.disableScissor(); }
        footer(g, (pending != null && buildIndex < pending.size() ? tr("Загрузка каталога… · ", "Loading catalog… · ") : "")
                + tr("Выбрано: ", "Selected: ") + settings().selected.size()
                + (BloodHelperClient.config().optimizer.enabled ? "" : tr(" · Optimizer выключен", " · Optimizer is off")));
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) { return search.mouseClicked(e, doubled) || super.panelMouseClicked(e, doubled); }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) { return search.mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) { return search.mouseReleased(e) || super.panelMouseReleased(e); }
    @Override public boolean keyPressed(KeyEvent e) { return search.keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return search.charTyped(e) || super.charTyped(e); }
}
