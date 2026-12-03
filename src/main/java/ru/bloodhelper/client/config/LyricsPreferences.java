package ru.bloodhelper.client.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded, persisted adjustments for one track/provider/record, separate from the legacy global offset. */
public final class LyricsPreferences {
    public Map<String, Integer> offsets = new LinkedHashMap<>();
    public Map<String, String> records = new LinkedHashMap<>();
    public int offset(String key) { Integer value = offsets == null ? null : offsets.get(key); return value == null ? 0 : Math.clamp(value, -30_000, 30_000); }
    public String preferredRecord(String key) { return records == null || records.get(key) == null ? "" : records.get(key); }
    public void setOffset(String key, int value) {
        if (key == null || key.isEmpty()) return;
        if (offsets == null) offsets = new LinkedHashMap<>();
        offsets.remove(key);
        if (value != 0) offsets.put(key, Math.clamp(value, -30_000, 30_000));
        trim(offsets);
    }
    public void preferRecord(String key, String id) {
        if (key == null || key.isEmpty() || id == null || !id.matches("[0-9]{1,20}")) return;
        if (records == null) records = new LinkedHashMap<>();
        records.remove(key); records.put(key, id); trim(records);
    }
    public void sanitize() {
        if (offsets == null) offsets = new LinkedHashMap<>();
        if (records == null) records = new LinkedHashMap<>();
        offsets.entrySet().removeIf(e -> invalidKey(e.getKey()) || e.getValue() == null || e.getValue() == 0);
        offsets.replaceAll((key, value) -> Math.clamp(value, -30_000, 30_000));
        records.entrySet().removeIf(e -> invalidKey(e.getKey()) || e.getValue() == null || !e.getValue().matches("[0-9]{1,20}"));
        trim(offsets); trim(records);
    }
    private static boolean invalidKey(String key) { return key == null || key.isEmpty() || key.length() > 1400; }
    private static void trim(Map<?, ?> map) { while (map.size() > 128) map.remove(map.keySet().iterator().next()); }
}
