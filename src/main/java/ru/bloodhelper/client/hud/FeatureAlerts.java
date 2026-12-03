package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;

/** Opt-in module alerts share the existing themed notification placement, without enabling its watchers. */
public final class FeatureAlerts {
    private static final Map<String, AlertTracker> CHANNELS = Map.of(
            "chatViolations", new AlertTracker(), "chatMentions", new AlertTracker(), "cooldownReady", new AlertTracker(), "spectatorTimer", new AlertTracker());
    private static Object connection;
    private static ClientConfig configuration;
    private FeatureAlerts() {}

    public static boolean push(String owner, String key, String title, String body, String icon) {
        var client = Minecraft.getInstance();
        var config = BloodHelperClient.config();
        syncSession(client);
        if (client.level == null || client.player == null || client.getConnection() == null || !ownerEnabled(owner, config)) return false;
        var tracker = CHANNELS.get(owner);
        boolean added = tracker != null && tracker.push("feature:" + owner + ":" + key, title, body, icon,
                Notifications.now(), config.notifications.durationSeconds * 1000L, NotificationPolicy.MAX_PENDING);
        if(added) NotificationInbox.record(owner,title,body);
        return added;
    }

    public static void tick(Minecraft client) {
        syncSession(client);
        var config = BloodHelperClient.config();
        CHANNELS.forEach((owner, tracker) -> {
            if (!ownerEnabled(owner, config)) tracker.clear();
        });
    }
    private static void syncSession(Minecraft client) {
        if (connection != client.getConnection() || client.level == null || configuration != BloodHelperClient.config()) {
            clear(); connection = client.getConnection(); configuration = BloodHelperClient.config();
        }
    }
    public static boolean ownerEnabled(String owner, ClientConfig config) {
        return switch (owner) {
            case "spectatorTimer" -> config.spectatorTimer.enabled;
            case "chatMentions" -> config.chatMentions.enabled && config.chatMentions.notification
                    && !config.streamer.hidesChat();
            case "chatViolations" -> config.chatViolations.enabled && config.chatViolations.notification && !config.streamer.hidesChat();
            case "cooldownReady" -> config.cooldownReady.enabled && config.cooldownReady.notify;
            default -> false;
        };
    }
    public static boolean enabled(ClientConfig config) {
        return ownerEnabled("chatViolations", config) || ownerEnabled("chatMentions", config) || ownerEnabled("cooldownReady", config) || ownerEnabled("spectatorTimer", config);
    }
    public static boolean displayAllowed(String key, ClientConfig config) {
        if (key.startsWith("feature:spectatorTimer:")) return ownerEnabled("spectatorTimer", config);
        if (key.startsWith("feature:chatViolations:")) return ownerEnabled("chatViolations", config);
        if (key.startsWith("feature:chatMentions:")) return ownerEnabled("chatMentions", config);
        if (key.startsWith("feature:cooldownReady:")) return ownerEnabled("cooldownReady", config);
        return config.notifications.enabled;
    }
    public static List<AlertTracker.Notice> snapshot() {
        if(NotificationInbox.snoozed()) return List.of();
        var config = BloodHelperClient.config();
        var notices = new ArrayList<AlertTracker.Notice>();
        CHANNELS.forEach((owner, tracker) -> {
            if (ownerEnabled(owner, config)) notices.addAll(tracker.snapshot(Notifications.now()));
            else tracker.clear();
        });
        notices.sort(Comparator.comparingLong(AlertTracker.Notice::createdAt));
        return List.copyOf(notices);
    }
    public static void clearOwner(String owner) { var tracker = CHANNELS.get(owner); if (tracker != null) tracker.clear(); }
    public static void clear() { CHANNELS.values().forEach(AlertTracker::clear); }
}
