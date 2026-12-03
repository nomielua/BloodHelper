package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Persistent item types, not an inventory snapshot or a pending drop authorization. */
public final class DropGuardSettings {
    public static final int MAX_ITEMS = 128;
    public boolean enabled = false;
    public List<Entry> protectedItems = new ArrayList<>();

    public static final class Entry {
        public String itemId = "";
        public String name = "";
        public String customName = "";
        public String itemModel = "";
        public String customModel = "";
        public Entry() {}
        public Entry(String itemId, String name, String customName, String itemModel, String customModel) {
            this.itemId = itemId; this.name = name; this.customName = customName;
            this.itemModel = itemModel; this.customModel = customModel;
        }
        public String key() { return itemId + '\0' + customName + '\0' + itemModel + '\0' + customModel; }
    }

    public void sanitize() {
        var unique = new LinkedHashMap<String, Entry>();
        if (protectedItems != null) for (Entry entry : protectedItems) {
            if (entry == null || entry.itemId == null || !entry.itemId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || entry.itemId.length() > 256 || entry.itemId.equals("minecraft:air")) continue;
            entry.name = clean(entry.name, 160);
            entry.customName = clean(entry.customName, 512);
            entry.itemModel = clean(entry.itemModel, 256);
            // A SHA-256 of the custom-model record, not arbitrary serialized server data.
            entry.customModel = entry.customModel == null ? "" : entry.customModel;
            if (!entry.customModel.isEmpty() && !entry.customModel.matches("[0-9a-f]{64}")) continue;
            unique.putIfAbsent(entry.key(), entry);
            if (unique.size() >= MAX_ITEMS) break;
        }
        protectedItems = new ArrayList<>(unique.values());
    }
    public static String clean(String text, int maximum) {
        return QuickCommandsSettings.clean(text, maximum);
    }
}
