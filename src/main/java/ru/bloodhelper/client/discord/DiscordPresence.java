package ru.bloodhelper.client.discord;

import com.google.gson.JsonObject;
import ru.bloodhelper.client.config.DiscordPresenceSettings;
import ru.bloodhelper.client.music.MediaSnapshot;

/** Immutable, already-redacted snapshot. No game objects are retained by the IPC worker. */
public record DiscordPresence(String details, String state, String imageText, long startedAtSeconds, String avatarNickname, String serverIconAddress) {
    public DiscordPresence(String details,String state,String imageText,long started,String nickname){this(details,state,imageText,started,nickname,"");}
    public static final long TRACK_MAX_AGE_NANOS = 5_000_000_000L;

    public DiscordPresence(String details, String state) {
        this(details, state, "BloodHelper · Fabric", 0, "");
    }

    public DiscordPresence(String details, String state, String imageText, long startedAtSeconds) {
        this(details, state, imageText, startedAtSeconds, "");
    }

    public static DiscordPresence capture(DiscordPresenceSettings settings, boolean streamer, boolean inWorld,
                                          String version, String nickname, String server, boolean singleplayer,
                                          MediaSnapshot media, long now, boolean russian) {
        return capture(settings, streamer, inWorld, version, nickname, server, singleplayer, media, now, russian, 0);
    }

    public static DiscordPresence capture(DiscordPresenceSettings settings, boolean streamer, boolean inWorld,
                                          String version, String nickname, String server, boolean singleplayer,
                                          MediaSnapshot media, long now, boolean russian, long joinedAtSeconds) {
        return capture(settings, streamer, inWorld, version, nickname, server, singleplayer,
                media, now, russian, joinedAtSeconds, "");
    }

    public static DiscordPresence capture(DiscordPresenceSettings settings, boolean streamer, boolean inWorld,
                                          String version, String nickname, String server, boolean singleplayer,
                                          MediaSnapshot media, long now, boolean russian, long joinedAtSeconds,
                                          String publicUid) {
        if (!settings.enabled || streamer) return null;
        String release = DiscordPresenceSettings.text(version, 24);
        String nick = settings.showNickname ? DiscordPresenceSettings.text(nickname, 48) : "";
        String detail;
        if (!inWorld) {
            detail = russian ? "В главном меню" : "In the main menu";
        } else if ("CUSTOM".equals(settings.activityMode)) {
            detail = DiscordPresenceSettings.text(settings.customText, 128);
            if (detail.isEmpty()) detail = russian ? "Играет в Minecraft" : "Playing Minecraft";
        } else if (singleplayer) {
            detail = russian ? "Одиночная игра" : "Singleplayer";
        } else {
            String address = DiscordPresenceSettings.text(server, 128);
            detail = address.isEmpty() ? (russian ? "Сетевая игра" : "Multiplayer")
                    : (russian ? "Играет на " : "Playing on ") + address;
        }
        String track = track(settings.showTrack, media, now);
        String state = nick;
        if (!nick.isEmpty() && settings.showNickname && publicUid != null && publicUid.matches("[1-9][0-9]{0,11}"))
            state += " · UID: " + publicUid;
        if (!release.isEmpty()) state = state.isEmpty() ? "v" + release : state + " · v" + release;
        if (!track.isEmpty()) {
            String listening = "♫ " + track;
            state = state.isEmpty() ? listening : state + " · " + listening;
        }
        return new DiscordPresence(DiscordPresenceSettings.text(detail, 128),
                DiscordPresenceSettings.text(state, 128),
                "BloodHelper" + (release.isEmpty() ? "" : " " + release) + " · Fabric",
                settings.showElapsed ? Math.max(0, joinedAtSeconds) : 0, nick, inWorld && !singleplayer && settings.showServerIcon ? DiscordPresenceSettings.text(server,128) : "");
    }

    static String track(boolean enabled, MediaSnapshot media, long now) {
        if (!enabled || media == null || !media.playing()) return "";
        long age = now - media.observedAtNanos();
        if (age < 0 || age > TRACK_MAX_AGE_NANOS) return "";
        return DiscordPresenceSettings.text(media.title(), 110);
    }

    static String serverIcon(String address) {
        if(address==null||address.length()>128||!address.matches("[A-Za-z0-9.\\[\\]:_-]+"))return "";
        String host=address.toLowerCase(java.util.Locale.ROOT);
        // Private networks cannot be reached by an external image service; keep them local.
        if(host.equals("localhost")||host.startsWith("localhost:")||host.endsWith(".local")||host.contains(".local:")
                ||host.matches("(?:127|10|0)\\..*")||host.startsWith("192.168.")||host.startsWith("169.254.")
                ||host.matches("172\\.(?:1[6-9]|2[0-9]|3[01])\\..*")||host.startsWith("[::1]")||host.startsWith("[fc")||host.startsWith("[fd")||host.startsWith("[fe80"))return "";
        return "https://api.mcsrvstat.us/icon/"+java.net.URLEncoder.encode(address,java.nio.charset.StandardCharsets.UTF_8).replace("+","%20");
    }
    JsonObject json() {
        JsonObject activity = new JsonObject();
        activity.addProperty("type", 0); // Playing; not a Spotify/listening session or media-control integration.
        activity.addProperty("details", details);
        if (!state.isEmpty()) activity.addProperty("state", state);
        JsonObject assets = new JsonObject();
        // The large asset is the player's head; the corner badge belongs to the server.
        String nickname=avatarNickname;
        boolean visible=nickname.matches("[A-Za-z0-9_]{3,16}");
        assets.addProperty("large_image","https://mc-heads.net/avatar/"+(visible?nickname:"Steve")+"/128.png");
        assets.addProperty("large_text",visible?nickname:"Minecraft");
        String icon=serverIcon(serverIconAddress);
        if(!icon.isEmpty()){
            assets.addProperty("small_image",icon);
            assets.addProperty("small_text",serverIconAddress);
        }
        activity.add("assets", assets);
        if (startedAtSeconds > 0) {
            JsonObject timestamps = new JsonObject();
            timestamps.addProperty("start", startedAtSeconds);
            activity.add("timestamps", timestamps);
        }
        return activity;
    }
}
