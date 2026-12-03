package ru.bloodhelper.client.modules;

import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;

import java.util.HashMap;
import java.util.Map;

/** Immutable sound-event gains, rebuilt only by settings/profile change notifications. */
public final class LegendarySoundVolume {
    public record Snapshot(float minecraftVolume, Map<Identifier, Float> gains, Map<Identifier, Float> soundFiles) {
        public Snapshot {
            minecraftVolume = (float) LegendarySoundGain.bounded(minecraftVolume);
            gains = Map.copyOf(gains);
            soundFiles = Map.copyOf(soundFiles);
        }
        public Snapshot(float minecraftVolume, Map<Identifier, Float> gains) { this(minecraftVolume, gains, Map.of()); }
        public Snapshot(Map<Identifier, Float> gains) { this(1, gains); }
        public float multiplier(Identifier event) { return minecraftVolume * (protectedGameSound(event) ? 1f : gains.getOrDefault(event, 1f)); }
        public float multiplier(Identifier event, Identifier soundFile) {
            if (protectedGameSound(event)) return minecraftVolume;
            float gain = gains.getOrDefault(event, 1f);
            if (soundFile != null) gain = Math.min(gain, soundFiles.getOrDefault(soundFile, 1f));
            return minecraftVolume * gain;
        }
        public boolean affects(Identifier event) { return minecraftVolume != 1 || gains.containsKey(event); }
        public boolean active() { return minecraftVolume != 1 || !gains.isEmpty(); }
    }

    private static final Snapshot VANILLA = new Snapshot(1, Map.of());
    private static final Snapshot MUTED = new Snapshot(0, Map.of());
    private static volatile Snapshot current = VANILLA;

    private LegendarySoundVolume() {}
    static boolean protectedGameSound(Identifier event) {
        if (event == null || !"minecraft".equals(event.getNamespace())) return false;
        String path = event.getPath();
        return path.equals("entity.generic.explode") || path.equals("entity.tnt.primed")
                || path.startsWith("entity.minecart.") || path.equals("entity.creeper.primed");
    }

    /** Call on the client thread after init, profile load, and every live GUI setting change. */
    public static void settingsChanged() {
        settingsChanged(BloodHelperClient.config().legendarySounds);
    }

    public static void settingsChanged(ClientConfig.LegendarySoundSettings settings) {
        Snapshot prepared = prepare(settings);
        // Preserve object identity so unchanged settings never trigger a channel-map traversal.
        if (!current.equals(prepared)) current = prepared;
    }

    static Snapshot prepare(ClientConfig.LegendarySoundSettings settings) {
        if (settings == null || !settings.enabled) return VANILLA;
        float minecraftVolume = (float) LegendarySoundGain.bounded(settings.minecraftVolume);
        // Per-legend edits under an overall mute cannot change any current channel gain.
        if (minecraftVolume == 0) return MUTED;
        Map<Identifier, Float> gains = new HashMap<>();
        Map<Identifier, Float> soundFiles = new HashMap<>();
        for (var entry : LegendarySoundCatalog.entries()) {
            float multiplier = LegendarySoundGain.multiplier(true, settings.volume, settings.abilityVolume(entry.id()));
            if (multiplier == 1) continue;
            for (String eventName : entry.events()) {
                add(gains, soundFiles, eventName, multiplier);
            }
        }
        for (var effect : KillEffectSoundCatalog.entries()) {
            float gain = LegendarySoundGain.multiplier(true, settings.killEffectsVolume,
                    "SELECTED".equals(settings.killEffectsMode) ? settings.killEffectVolume(effect.id()) : 1);
            if (gain != 1) for (String event : effect.events()) add(gains, soundFiles, event, gain);
        }
        return minecraftVolume == 1 && gains.isEmpty() ? VANILLA : new Snapshot(minecraftVolume, gains, soundFiles);
    }

    private static void add(Map<Identifier, Float> gains, Map<Identifier, Float> files, String name, float gain) {
        Identifier event = Identifier.tryParse(name);
        if (event == null || protectedGameSound(event)) return;
        // Shared events must not be restored by a later control, or attenuated twice.
        gains.merge(event, gain, Math::min);
        // Exact file aliases from the server sounds.json. Do not match whole namespaces or vanilla filenames.
        if (event.getNamespace().equals("bloodstone") || event.getNamespace().equals("blooddonate")
                || event.getNamespace().equals("minecraft") && event.getPath().startsWith("custom.")) {
            Identifier file = Identifier.fromNamespaceAndPath(event.getNamespace(), event.getPath().replace('.', '/'));
            files.merge(file, gain, Math::min);
        }
    }

    public static Snapshot snapshot() { return current; }
    public static boolean active() { return current.active(); }
    public static float multiplier(Identifier event) { return current.multiplier(event); }
    public static float scale(float vanillaGain, Identifier event) {
        return scale(vanillaGain, event, null);
    }
    public static float scale(float vanillaGain, Identifier event, Identifier soundFile) {
        Snapshot snapshot = current;
        if (!snapshot.active()) return vanillaGain;
        return LegendarySoundGain.apply(vanillaGain, snapshot.multiplier(event, soundFile));
    }
}
