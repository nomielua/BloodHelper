package ru.bloodhelper.client.config;

import java.util.List;
import java.util.Locale;

/** Render preferences only: no world time, weather, biome, light-engine or options writes. */
public final class WorldVisualSettings {
    public static final List<String> TIMES = List.of("DAY", "EVENING", "NIGHT", "CUSTOM");
    public static final List<String> WEATHER = List.of("CLEAR", "RAIN", "SNOW");
    public boolean timeEnabled;
    public String timePreset = "DAY";
    public int customTime = 6000;
    public boolean weatherEnabled;
    public String weather = "CLEAR";
    public int precipitationPercent = 100;
    public boolean fullBrightEnabled;
    public int brightnessPercent = 100;
    public boolean ambienceEnabled;
    public String biome = "minecraft:pale_garden";

    public void sanitize() {
        timePreset = choice(timePreset, TIMES, "DAY");
        weather = choice(weather, WEATHER, "CLEAR");
        customTime = Math.clamp(customTime, 0, 23999);
        precipitationPercent = Math.clamp(precipitationPercent, 10, 100);
        brightnessPercent = Math.clamp(brightnessPercent, 0, 100);
        biome = biome == null ? "minecraft:pale_garden" : biome.strip().toLowerCase(Locale.ROOT);
        if (!biome.contains(":")) biome = "minecraft:" + biome;
        if (biome.length() > 160 || !biome.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) biome = "minecraft:pale_garden";
    }

    private static String choice(String value, List<String> choices, String fallback) {
        String normalized = value == null ? fallback : value.strip().toUpperCase(Locale.ROOT);
        return choices.contains(normalized) ? normalized : fallback;
    }

    public int selectedTime() {
        return switch (timePreset == null ? "DAY" : timePreset) {
            case "EVENING" -> 12700;
            case "NIGHT" -> 18000;
            case "CUSTOM" -> Math.clamp(customTime, 0, 23999);
            default -> 6000;
        };
    }

    /** Only the time-of-day component changes; the world's moon/day cycle is preserved. */
    public long visualDayTime(long original) {
        return timeEnabled ? Math.floorDiv(original, 24000L) * 24000L + selectedTime() : original;
    }

    public float rain(float original) {
        return weatherEnabled ? ("CLEAR".equals(weather) ? 0 : Math.clamp(precipitationPercent, 10, 100) / 100f) : original;
    }

    public float thunder(float original) { return weatherEnabled ? 0 : original; }

    /** Effective render strength, also used to invalidate a cached lightmap on settings changes. */
    public float fullBrightStrength() {
        return fullBrightEnabled ? Math.clamp(brightnessPercent, 0, 100) / 100f : 0;
    }

    /** Native lightmap night-vision interpolation, without granting a potion effect. */
    public float nightVision(float original) {
        float strength = fullBrightStrength();
        return strength > 0 ? Math.max(original, strength) : original;
    }

    /** A neutral light floor for newer lightmaps whose night-vision color depends on the biome. */
    public float ambientLight(float original) {
        float strength = fullBrightStrength();
        return strength > 0 ? Math.max(original, strength) : original;
    }
}
