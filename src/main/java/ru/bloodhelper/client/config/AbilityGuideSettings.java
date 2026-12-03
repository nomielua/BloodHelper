package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** A bounded local notebook of item descriptions explicitly opened by the player. */
public final class AbilityGuideSettings {
    public boolean enabled = false;
    public List<Entry> entries = new ArrayList<>();
    public static final int LIMIT = 64;
    public static final class Entry {
        public String id = "", name = "", itemId = "minecraft:air", notes = "";
        public List<String> description = new ArrayList<>();
    }
    public void sanitize() {
        var valid = new LinkedHashMap<String, Entry>();
        if (entries != null) for (Entry entry : entries) {
            if (entry == null || entry.id == null || !entry.id.matches("[0-9a-f]{64}")) continue;
            entry.name = clean(entry.name, 128);
            if (entry.name.isBlank()) continue;
            entry.itemId = clean(entry.itemId, 128);
            if (!entry.itemId.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) entry.itemId = "minecraft:air";
            entry.notes = clean(entry.notes, 384);
            entry.description = new ArrayList<>(entry.description == null ? List.of() : entry.description.stream()
                    .limit(64).map(line -> clean(line, 512)).toList());
            valid.putIfAbsent(entry.id, entry);
            if (valid.size() == LIMIT) break;
        }
        entries = new ArrayList<>(valid.values());
    }
    public Entry remember(Entry observation) {
        sanitize();
        for (Entry entry : entries) if (entry.id.equals(observation.id)) {
            entry.name = observation.name; entry.itemId = observation.itemId;
            entry.description = new ArrayList<>(observation.description);
            return entry; // Manual notes survive refreshed server descriptions.
        }
        entries.addFirst(observation);
        if (entries.size() > LIMIT) entries.removeLast();
        return observation;
    }
    public static String clean(String value, int limit) {
        if (value == null || limit <= 0) return "";
        StringBuilder safe = new StringBuilder(Math.min(limit, value.length()));
        for (int offset = 0; offset < value.length();) {
            int cp = value.codePointAt(offset);
            offset += Character.charCount(cp);
            if (cp == 0xA7) {
                if (offset < value.length()) offset += Character.charCount(value.codePointAt(offset));
                continue;
            }
            if (cp >= 0xD800 && cp <= 0xDFFF) continue;
            if (Character.isISOControl(cp) || Character.getType(cp) == Character.LINE_SEPARATOR
                    || Character.getType(cp) == Character.PARAGRAPH_SEPARATOR) cp = ' ';
            safe.appendCodePoint(cp);
        }
        String text = safe.toString().strip();
        int end = Math.min(limit, text.length());
        if (end > 0 && end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return text.substring(0, end);
    }
}
