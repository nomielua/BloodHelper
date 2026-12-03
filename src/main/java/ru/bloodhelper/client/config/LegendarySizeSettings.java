package ru.bloodhelper.client.config;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import ru.bloodhelper.client.modules.LegendaryItemCatalog;

/** Client-side appearance only; the module is opt-in and does not alter item/entity data. */
public final class LegendarySizeSettings {
    public boolean enabled = false;
    public List<SelectedItem> selectedItems = new ArrayList<>();
    public static final class SelectedItem {
        public DropGuardSettings.Entry item = new DropGuardSettings.Entry();
        public int percent = 100;
        public boolean handEnabled = true;
        public SelectedItem() {}
        public SelectedItem(DropGuardSettings.Entry item) { this.item = item; }
    }
    public SelectedItem selected(String key) {
        if (selectedItems == null) return null;
        for (var entry : selectedItems) if (entry != null && entry.item != null && entry.item.key().equals(key)) return entry;
        return null;
    }
    public void sanitize() {
        var choices = new LinkedHashMap<String, SelectedItem>();
        if (selectedItems != null) for (var entry : selectedItems) {
            if (entry == null || entry.item == null) continue;
            var identity = new DropGuardSettings(); identity.protectedItems.add(entry.item); identity.sanitize();
            if (identity.protectedItems.isEmpty() || LegendaryItemCatalog.model(entry.item.itemModel) != null) continue;
            entry.percent = Math.clamp(entry.percent, 10, 500);
            choices.putIfAbsent(entry.item.key(), entry);
            if (choices.size() >= DropGuardSettings.MAX_ITEMS) break;
        }
        selectedItems = new ArrayList<>(choices.values());
    }
    public float scale(String id, boolean firstPerson) {
        if (!enabled || !firstPerson || id == null || !id.startsWith("selected:")) return 1;
        var entry = selected(id.substring("selected:".length()));
        return entry == null || !entry.handEnabled ? 1 : Math.clamp(entry.percent, 10, 500) / 100f;
    }
}
