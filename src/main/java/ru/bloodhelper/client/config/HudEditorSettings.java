package ru.bloodhelper.client.config;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;

/** Editor preferences and independent locks for the normal and combat layouts. */
public final class HudEditorSettings {
    public boolean showChatEditor = true;
    public boolean chatEditingEnabled = false;
    public InventoryUiSettings.Position chatPanel = new InventoryUiSettings.Position();
    public boolean snapping = true;
    public boolean guides = true;
    public int gap = 8;
    public boolean adaptive = false;
    public Map<String, HudEdgeAnchor> edgeAnchors = new LinkedHashMap<>();
    public Set<String> normalLocks = new LinkedHashSet<>();
    public Set<String> combatLocks = new LinkedHashSet<>();

    public Set<String> locks(boolean combat) { return combat ? combatLocks : normalLocks; }
    public void sanitize() {
        if (chatPanel == null) chatPanel = new InventoryUiSettings.Position();
        chatPanel.sanitize();
        gap = Math.clamp(gap, 0, 32);
        normalLocks = clean(normalLocks);
        combatLocks = clean(combatLocks);
        var anchors = new LinkedHashMap<String, HudEdgeAnchor>();
        if (edgeAnchors != null) for (var entry : edgeAnchors.entrySet()) {
            if (anchors.size() >= CombatHudSettings.MAX_POSES * 2) break;
            if (entry.getKey() != null && entry.getKey().matches("(?:normal|combat):[A-Za-z0-9_.:/-]{1,160}")
                    && entry.getValue() != null && entry.getValue().valid()) anchors.put(entry.getKey(), entry.getValue());
        }
        edgeAnchors = anchors;
    }
    private static Set<String> clean(Set<String> keys) {
        var result = new LinkedHashSet<String>();
        if (keys != null) for (var key : keys) {
            if (result.size() == CombatHudSettings.MAX_POSES) break;
            if (CombatHudSettings.validKey(key)) result.add(key);
        }
        return result;
    }
}
