package ru.bloodhelper.client.policy;

import java.util.Set;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.ConfigStore;

/** Applies local Safe Mode and keeps network-dependent modules disabled. */
public final class RemoteModulePolicy {
    private static final Set<String> OFFLINE_DISABLED = Set.of(
            "aiAssistant", "discordPresence", "inventoryProfiles", "otherTiers", "plasmoVoice",
            "quickCommands", "resourcePack", "saturation", "simpleVoice", "skins");
    private static ClientConfig source;
    private static final ClientConfig runtime = new ClientConfig();
    private static long revision = Long.MIN_VALUE;

    private RemoteModulePolicy() {}

    public static boolean availableOffline(String id) { return !OFFLINE_DISABLED.contains(id); }

    public static boolean allows(String id, boolean localSafe) {
        return ModulePolicy.MODULES.contains(id) && availableOffline(id)
                && !(localSafe && ModulePolicy.SAFE_BLOCKS.contains(id));
    }

    public static ClientConfig runtime() {
        ClientConfig saved = ConfigStore.get();
        long next = ConfigStore.revision();
        if (source != saved || revision != next) {
            RuntimeConfig.refresh(runtime, saved, null, false);
            RuntimeConfig.disableOffline(runtime, saved, OFFLINE_DISABLED);
            runtime.music.lyricsMode = "OFF";
            source = saved;
            revision = next;
        }
        return runtime;
    }

    public static String status(boolean russian) { return russian ? "Офлайн-версия" : "Offline edition"; }

    public static String restrictionReason(String id, boolean russian) {
        if (!availableOffline(id)) return russian ? "Недоступно в офлайн-версии" : "Unavailable in the offline edition";
        return russian ? "Отключено в Safe Mode" : "Disabled in Safe Mode";
    }

    public static void initialize() {}
    public static boolean tick() { return false; }
    public static boolean fallback() { return false; }
    public static void beginFrame() {}
}
