package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.gui.UiLanguage;

/** Selected item totals in one labelled panel or independently positioned counters. */
public final class ItemCounterWidget {
    private record Entry(String id, ItemStack icon, String name, int count) {}
    private record Descriptor(String id, ItemStack defaultIcon, String name) {}
    private static List<String> cachedSelection = List.of();
    private static List<Descriptor> cachedDescriptors = List.of();
    private static String cachedLanguage;
    private static Object cachedTranslations;
    private static final int[] PREVIEW_COUNTS = {2, 16, 24, 64, 6, 12, 8, 32};
    private static final int HEADER_HEIGHT = 21;
    private ItemCounterWidget() {}

    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var settings = c.itemCounter;
        var snapshot = preview ? null : InventorySnapshot.capture();
        List<Entry> entries = new ArrayList<>(8);
        for (Descriptor descriptor : descriptors(c)) {
            if (entries.size() == 8) break;
            // Only static descriptions are cached. Counts and the server item's model/components
            // still come from the current inventory, including replacement/custom-named stacks.
            int count = preview ? PREVIEW_COUNTS[entries.size()] : snapshot.count(descriptor.id());
            if (settings.hideZero && count == 0) continue;
            ItemStack icon = preview ? descriptor.defaultIcon()
                    : snapshot.icons().getOrDefault(descriptor.id(), descriptor.defaultIcon());
            entries.add(new Entry(descriptor.id(), icon, descriptor.name(), count));
        }
        if ("SEPARATE".equals(settings.layout)) {
            renderSeparate(g, c, entries);
            return;
        }
        if (entries.isEmpty() && !preview) return;

        boolean vertical = "VERTICAL".equals(settings.orientation);
        int cellWidth = settings.showNames ? 86 : 43;
        int rowHeight = vertical ? 25 : settings.showNames ? 57 : 42;
        String title = HudStyle.tr(c, "Счётчик предметов", "Item Counter");
        int contentWidth = vertical ? (settings.showNames ? 174 : 90) : Math.max(1, entries.size()) * cellWidth;
        int width = c.hudTitle("itemCounter") ? Math.max(Math.max(113, HudStyle.strongWidth(title) + 32), contentWidth)
                : entries.isEmpty() ? Math.max(113, contentWidth) : contentWidth;
        int headerHeight = c.hudTitle("itemCounter") ? HEADER_HEIGHT : 0;
        int height = headerHeight + Math.max(1, vertical ? entries.size() : 1) * rowHeight;
        HudRenderer.begin(g, "itemCounter", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (settings.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("itemCounter")) {
                HudStyle.divider(g, 6, 19, width - 12);
                UiIcons.draw(g, "modules", 5, 4, 12, HudStyle.MUTED);
                HudStyle.strong(g, title, 25, 3, HudStyle.TEXT, settings.shadow);
            }
            if (entries.isEmpty()) {
                HudStyle.label(g, HudStyle.fitLabel(HudStyle.tr("Выбери предметы", "Select items"), width - 12),
                        6, headerHeight + 6, HudStyle.MUTED, settings.shadow);
            }
            for (int i = 0; i < entries.size(); i++) {
                if (vertical) {
                    int y = headerHeight + i * rowHeight;
                    if (c.hudTitle("itemCounter") && i > 0) HudStyle.divider(g, 7, y - 1, width - 14);
                    renderRow(g, c, entries.get(i), y, width);
                } else {
                    // A small selection still fills the title's minimum width evenly.
                    int x = i * width / entries.size();
                    int actualWidth = (i + 1) * width / entries.size() - x;
                    if (c.hudTitle("itemCounter") && i > 0) HudStyle.separator(g, x, headerHeight + 3, rowHeight - 8);
                    renderCell(g, c, entries.get(i), x, headerHeight, actualWidth);
                }
            }
        } finally { g.pose().popMatrix(); }
    }

    private static List<Descriptor> descriptors(ClientConfig config) {
        Object translations = UiLanguage.cacheToken();
        List<String> selection = config.itemCounter.items;
        if (translations == cachedTranslations && java.util.Objects.equals(config.language, cachedLanguage)
                && cachedSelection.equals(selection)) return cachedDescriptors;
        List<Descriptor> descriptors = new ArrayList<>();
        for (String raw : new LinkedHashSet<>(selection)) {
            Identifier id = raw == null ? null : Identifier.tryParse(raw);
            // DefaultedRegistry#getValue silently returns AIR for unknown keys, so check first.
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            ItemStack defaultIcon = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            if (defaultIcon.isEmpty()) continue;
            // Totals aggregate all variants of a base item, so use that base item's translated
            // name rather than caching the custom name of one particular server stack.
            descriptors.add(new Descriptor(id.toString(), defaultIcon, UiLanguage.text(defaultIcon.getHoverName())));
        }
        // Keep an independent copy: settings can be edited in place or replaced by a profile.
        cachedSelection = new ArrayList<>(selection);
        cachedLanguage = config.language;
        cachedTranslations = translations;
        return cachedDescriptors = List.copyOf(descriptors);
    }

    private static void renderSeparate(GuiGraphicsExtractor g, ClientConfig c, List<Entry> entries) {
        var settings = c.itemCounter;
        int width = settings.showNames ? 174 : 43;
        int height = settings.showNames ? 28 : 42;
        for (Entry entry : entries) {
            HudRenderer.begin(g, "itemCounter." + entry.id(), settings.partPosition(entry.id()), "LEFT", false, width, height);
            try {
                if (settings.background) HudStyle.panel(g, width, height, c);
                if (settings.showNames) renderRow(g, c, entry, 2, width);
                else renderCell(g, c, entry, 0, 0, width);
            } finally { g.pose().popMatrix(); }
        }
    }

    private static void renderRow(GuiGraphicsExtractor g, ClientConfig c, Entry item, int y, int width) {
        var settings = c.itemCounter;
        g.item(item.icon(), 5, y + 2);
        String count = HudStyle.fitStrong(Integer.toString(item.count()), width - 36);
        int countX = width - 7 - HudStyle.strongWidth(count);
        if (settings.showNames)
            HudStyle.text(g, HudStyle.fit(item.name(), countX - 32), 27, y + 3, HudStyle.MUTED, settings.shadow);
        HudStyle.strong(g, count, countX, y + 3, color(item, settings), settings.shadow);
    }

    private static void renderCell(GuiGraphicsExtractor g, ClientConfig c, Entry item, int x, int y, int width) {
        var settings = c.itemCounter;
        g.item(item.icon(), x + (width - 16) / 2, y + 3);
        if (settings.showNames) {
            String name = HudStyle.fit(item.name(), width - 12);
            HudStyle.text(g, name, x + (width - HudStyle.width(name)) / 2, y + 23, HudStyle.MUTED, settings.shadow);
        }
        String count = HudStyle.fitStrong(Integer.toString(item.count()), width - 6);
        HudStyle.strong(g, count, x + (width - HudStyle.strongWidth(count)) / 2, y + (settings.showNames ? 38 : 23), color(item, settings), settings.shadow);
    }

    private static int color(Entry entry, ClientConfig.ItemCounterSettings settings) {
        return entry.count() <= settings.lowCount ? 0xFFFF6570 : HudStyle.TEXT;
    }
}
