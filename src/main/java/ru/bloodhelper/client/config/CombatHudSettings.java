package ru.bloodhelper.client.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Combat placement overrides, independent from every normal HUD position. */
public final class CombatHudSettings {
    private static final Set<String> WIDGETS = Set.of("cooldowns", "pvp", "music", "notifications", "effects",
            "performance", "session", "waypoints", "sizeTimer", "armor", "itemCounter", "watermark",
            "armor.head", "armor.chest", "armor.legs", "armor.feet", "blastLeggings",
            "reachDisplay", "comboCounter", "saturation", "generalHud.fps", "generalHud.cps", "generalHud.ram",
            "generalHud.compass", "generalHud.playtime", "generalHud.days", "generalHud.keys", "generalHud.speed");
    public static final int MAX_POSES = 288;
    public BlastLeggingsSettings blastLeggings = new BlastLeggingsSettings();
    public boolean enabled = false;
    public boolean useCombatLayout = true;
    public int moduleRevision;
    public boolean compactMusic = true;
    public int layoutRevision;
    public Map<String, Pose> layout = new LinkedHashMap<>();

    public static final class Pose {
        public ClientConfig.HudPosition position = new ClientConfig.HudPosition(.5, .5);
        public String alignment = "LEFT";
        public boolean bottom;
        public Pose() { }
        public Pose(ClientConfig.HudPosition source, String alignment, boolean bottom) {
            position = new ClientConfig.HudPosition(source.x, source.y);
            position.scale = source.scale;
            this.alignment = alignment;
            this.bottom = bottom;
        }
        public void sanitize() {
            if (position == null) position = new ClientConfig.HudPosition(.5, .5);
            position.x = finite(position.x, .5, 0, 1);
            position.y = finite(position.y, .5, 0, 1);
            position.scale = finite(position.scale, ClientConfig.DEFAULT_HUD_SCALE,
                    ClientConfig.MIN_HUD_SCALE, ClientConfig.MAX_HUD_SCALE);
            if (!"LEFT".equals(alignment) && !"CENTER".equals(alignment) && !"RIGHT".equals(alignment)) alignment = "LEFT";
        }
    }

    public void sanitize() {
        if (blastLeggings == null) blastLeggings = new BlastLeggingsSettings();
        blastLeggings.sanitize();
        var safe = new LinkedHashMap<String, Pose>();
        if (layout != null) for (var entry : layout.entrySet()) {
            if (safe.size() >= MAX_POSES) break;
            if (!validKey(entry.getKey()) || entry.getValue() == null) continue;
            entry.getValue().sanitize();
            safe.put(entry.getKey(), entry.getValue());
        }
        layout = safe;
    }
    /** Preserve both former module switches on the first load. */
    public void migrateModules(ClientConfig.PvpSettings timer) {
        if (moduleRevision >= 1) return;
        useCombatLayout = enabled;
        enabled = enabled || timer.enabled;
        moduleRevision = 1;
    }
    public static boolean validKey(String key) {
        if (key == null) return false;
        return WIDGETS.contains(key) || key.startsWith("itemCounter.") && key.length() <= 140
                && key.substring("itemCounter.".length()).matches("[a-z0-9_.-]+:[a-z0-9/._-]+");
    }
    /** Migrate only the old automatic cooldown preset; keep hand-edited layouts. */
    public void migrateCooldownPreset(ClientConfig.CooldownSettings normal) {
        if (layoutRevision >= 1) return;
        Pose old = layout.get("cooldowns");
        if (old != null && old.position.x == .27 && old.position.y == .36
                && "LEFT".equals(old.alignment) && !old.bottom) {
            layout.put("cooldowns", new Pose(normal.position, normal.alignment, normal.bottom));
        }
        layoutRevision = 1;
    }
    /** Copy exactly once. Combat never shares a mutable HudPosition with the normal layout. */
    public Pose ensure(String key, ClientConfig.HudPosition normal, String alignment, boolean bottom) {
        Pose found = layout.get(key);
        if (found != null) return found;
        var result = initialPose(key, normal, alignment, bottom);
        if (validKey(key)) {
            if (layout.size() >= MAX_POSES) {
                String oldestItem = layout.keySet().stream().filter(k -> k.startsWith("itemCounter.")).findFirst()
                        .orElse(layout.keySet().iterator().next());
                layout.remove(oldestItem);
            }
            layout.put(key, result);
        }
        return result;
    }
    public static Pose initialPose(String key, ClientConfig.HudPosition normal, String alignment, boolean bottom) {
        var pose = new Pose(normal, alignment, bottom);
        switch (key) {
            case "pvp" -> { pose.position.x = .5; pose.position.y = .69; pose.alignment = "CENTER"; pose.bottom = false; }
            case "armor" -> { pose.position.x = .73; pose.position.y = .59; pose.alignment = "RIGHT"; pose.bottom = false; }
            case "armor.head", "armor.chest", "armor.legs", "armor.feet" -> {
                int slot = switch (key) { case "armor.head" -> 0; case "armor.chest" -> 1; case "armor.legs" -> 2; default -> 3; };
                pose.position.x = .73; pose.position.y = .34 + slot * .095;
                pose.alignment = "RIGHT"; pose.bottom = false;
            }
            default -> { }
        }
        return pose;
    }
    private static double finite(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
}
