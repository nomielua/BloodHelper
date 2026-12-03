package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Registry identities only. An empty potion id matches every variant of the item. */
public final class DroppedItemFilterSettings {
    public boolean enabled;
    public List<Entry> selected = new ArrayList<>();
    public static final int MAX_ENTRIES = 4096;
    public static final class Entry {
        public String itemId = "", potionId = "";
        public Entry() {}
        public Entry(String itemId, String potionId) { this.itemId = itemId; this.potionId = potionId; }
        public String key() { return itemId + '\0' + potionId; }
    }
    public static boolean validId(String id) {
        return id != null && id.length() <= 256 && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }
    public void sanitize() {
        var unique = new LinkedHashMap<String, Entry>();
        if (selected != null) for (Entry entry : selected) {
            if (entry == null || !validId(entry.itemId) || entry.itemId.equals("minecraft:air")) continue;
            if (entry.potionId == null) entry.potionId = "";
            if (!entry.potionId.isEmpty() && !validId(entry.potionId)) continue;
            unique.putIfAbsent(entry.key(), entry);
            if (unique.size() == MAX_ENTRIES) break;
        }
        selected = new ArrayList<>(unique.values());
    }
}
