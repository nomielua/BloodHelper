package ru.bloodhelper.client.discord;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.music.MediaSnapshot;
import static ru.bloodhelper.client.discord.DiscordRpcSession.Status;

/** Only this adapter reads Minecraft/config; IPC only sees immutable strings. */
public final class DiscordPresenceModule {
    private static final DiscordPresenceService SERVICE = new DiscordPresenceService();
    private static final String VERSION = FabricLoader.getInstance().getModContainer(BloodHelperClient.MOD_ID)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(BloodHelperClient.VERSION);
    private static boolean connected;
    private static long joinedAtSeconds;
    private static final PresenceCaptureGate CAPTURE = new PresenceCaptureGate();
    private static final long STARTED_AT = System.currentTimeMillis() / 1000;
    private DiscordPresenceModule() { }

    public static void joined() { CAPTURE.invalidate(); connected = true; joinedAtSeconds = System.currentTimeMillis() / 1000; }
    public static void disconnected() { CAPTURE.invalidate(); connected = false; joinedAtSeconds = 0; }

    public static void tick(Minecraft client, MediaSnapshot media) {
        var config = BloodHelperClient.config();
        var settings = config.discordPresence;
        boolean inWorld = connected && client.level != null && client.player != null;
        Status inactive = !settings.enabled ? Status.OFF
                : config.streamer.enabled ? Status.STREAMER : Status.NO_WORLD;
        // Avoid even collecting identifying game data when disabled or private.
        boolean allowed = settings.enabled && !config.streamer.enabled;
        if (!allowed) { CAPTURE.invalidate(); SERVICE.update(null,inactive); return; }
        String uid = settings.showNickname ? ru.bloodhelper.client.access.StaffAccess.uid() : "";
        long now = System.nanoTime();
        if (!CAPTURE.due(now,ru.bloodhelper.client.config.ConfigStore.revision(),uid)) return;
        String nickname = allowed && settings.showNickname ? (client.player == null ? client.getUser().getName() : client.player.getGameProfile().name()) : "";
        String publicUid = uid;
        String server = allowed && inWorld && client.getCurrentServer() != null
                ? client.getCurrentServer().ip : "";
        var presence = DiscordPresence.capture(settings, config.streamer.enabled, inWorld, VERSION, nickname, server,
                client.hasSingleplayerServer(), media, now, !"en".equals(config.language), inWorld ? joinedAtSeconds : STARTED_AT, publicUid);
        SERVICE.update(presence, inactive);
    }

    /** Optional metadata consumer, independent of the island visibility. No player commands are sent. */
    public static boolean needsMedia() {
        var config = BloodHelperClient.config();
        return connected && config.discordPresence.enabled && config.discordPresence.showTrack
                && !config.streamer.enabled;
    }

    public static String statusText() {
        boolean ru = !"en".equals(BloodHelperClient.config().language);
        return switch (SERVICE.status()) {
            case OFF -> ru ? "Выключено" : "Off";
            case INVALID_ID -> ru ? "Ошибка подключения к Discord" : "Discord connection error";
            case STREAMER -> ru ? "Скрыто: Streamer Mode" : "Hidden: Streamer Mode";
            case NO_WORLD -> ru ? "Ожидание входа в мир" : "Waiting for a world";
            case CONNECTING -> ru ? "Подключение к Discord…" : "Connecting to Discord…";
            case UPDATING -> ru ? "Обновление статуса…" : "Updating presence…";
            case CONNECTED -> ru ? "Discord подтвердил обновление" : "Discord acknowledged the update";
            case RETRYING -> ru ? "Discord недоступен / отказ; переподключение через 1–10 с" : "Discord unavailable / rejected; retry in 1–10 s";
            case STOPPED -> ru ? "Остановлено" : "Stopped";
        };
    }
    public static void close() { connected = false; joinedAtSeconds = 0; SERVICE.close(); }
}
