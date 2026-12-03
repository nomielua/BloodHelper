package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A snapshot of Controls; rebuilding and filtering happen on edits, never per rendered row. */
public final class BindManagerModel {
    public enum Filter { BLOODHELPER, ALL, CONFLICTS }
    public record Binding(String id, String label, String category, String key, String defaultKey,
                          String keyLabel, boolean bloodhelper, boolean unbound) {
        public boolean isDefault() { return key.equals(defaultKey); }
    }
    private BindManagerModel() {}
    // These exact vanilla actions are dispatched only while key.debug.modifier is held.
    // Other mods' mappings are never inferred to have a modifier from their category/defaults.
    private static final Set<String> DEBUG_CHORDS = Set.of(
            "key.debug.clearChat", "key.debug.copyLocation", "key.debug.copyRecreateCommand", "key.debug.crash",
            "key.debug.debugOptions", "key.debug.dumpDynamicTextures", "key.debug.dumpVersion", "key.debug.focusPause",
            "key.debug.fpsCharts", "key.debug.networkCharts", "key.debug.profiling", "key.debug.profilingChart",
            "key.debug.reloadChunk", "key.debug.reloadResourcePacks", "key.debug.showAdvancedTooltips",
            "key.debug.showChunkBorders", "key.debug.showHitboxes", "key.debug.spectate", "key.debug.switchGameMode");
    public static boolean debugChord(String id) { return DEBUG_CHORDS.contains(id); }

    /** Includes default collisions between mods; excludes only proven native input contexts. */
    public static Map<String, List<String>> conflicts(List<Binding> bindings) {
        Binding modifier = bindings.stream().filter(binding -> binding.id().equals("key.debug.modifier")).findFirst().orElse(null);
        Map<String, List<Binding>> byKey = new HashMap<>();
        for (Binding binding : bindings) if (!binding.unbound()) {
            if (debugChord(binding.id()) && modifier != null && modifier.unbound()) continue;
            String key = debugChord(binding.id()) && modifier != null ? modifier.key() + "+" + binding.key() : binding.key();
            byKey.computeIfAbsent(key, ignored -> new ArrayList<>()).add(binding);
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (List<Binding> group : byKey.values()) for (Binding binding : group) {
            List<String> others = group.stream()
                    .filter(other -> !other.id().equals(binding.id()) && !intentionalNativePair(binding, other))
                    .map(Binding::id).toList();
            if (!others.isEmpty()) result.put(binding.id(), others);
        }
        return Map.copyOf(result);
    }
    private static boolean intentionalNativePair(Binding first, Binding second) {
        if (Set.of("key.debug.modifier", "key.debug.overlay").contains(first.id())
                && Set.of("key.debug.modifier", "key.debug.overlay").contains(second.id())) return true;
        return first.isDefault() && second.isDefault()
                && Set.of("key.debug.copyLocation", "key.debug.crash").contains(first.id())
                && Set.of("key.debug.copyLocation", "key.debug.crash").contains(second.id());
    }

    public static List<Binding> filter(List<Binding> all, Map<String, List<String>> conflicts, Filter filter, String query) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return all.stream().filter(binding -> switch (filter) {
                    case BLOODHELPER -> binding.bloodhelper();
                    case ALL -> true;
                    case CONFLICTS -> conflicts.containsKey(binding.id());
                })
                .filter(binding -> needle.isEmpty() || contains(binding.label(), needle) || contains(binding.category(), needle)
                        || contains(binding.keyLabel(), needle) || contains(binding.id(), needle))
                .toList();
    }
    private static boolean contains(String value, String needle) { return value.toLowerCase(Locale.ROOT).contains(needle); }
}
