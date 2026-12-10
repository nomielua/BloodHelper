package ru.bloodhelper.client.music;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Immutable application catalogue, independent of the currently playing track. */
public record MediaSources(List<Source> apps, String activeId) {
    public record Source(String id, boolean playing) {
        public String label() { return labelFor(id); }
    }
    public MediaSources { apps = List.copyOf(apps); activeId = cleanId(activeId); }
    public static MediaSources empty() { return new MediaSources(List.of(), ""); }
    public static String cleanId(String value) {
        return value == null || value.length() > 512 || value.codePoints().anyMatch(Character::isISOControl)
                ? "" : value.strip();
    }
    public static String labelFor(String id) {
        String clean = cleanId(id), lower = clean.toLowerCase(Locale.ROOT);
        if (LocalMusicController.SOURCE.equals(clean)) return "Local music";
        if (lower.contains("yamusic-rs") || lower.contains("yamusic_rs") || lower.contains("yamusicrs")) return "Яндекс Музыка RS";
        if (lower.contains("spotify")) return "Spotify";
        if (lower.contains("yandex") || lower.contains("яндекс")) return "Яндекс Музыка";
        if (lower.contains("soundcloud")) return "SoundCloud";
        if (lower.contains("chrome")) return "Chrome";
        if (lower.contains("msedge")) return "Microsoft Edge";
        if (lower.contains("firefox")) return "Firefox";
        if (lower.contains("vlc")) return "VLC";
        if (clean.startsWith("org.mpris.MediaPlayer2.")) clean = clean.substring("org.mpris.MediaPlayer2.".length());
        int slash = Math.max(clean.lastIndexOf('/'), clean.lastIndexOf('\\'));
        String name = clean.substring(slash + 1).replaceAll("(?i)\\.exe$", "")
                .replaceAll("[\\p{Cf}]|§.", "");
        return name.codePoints().limit(56).collect(StringBuilder::new, StringBuilder::appendCodePoint,
                StringBuilder::append).toString();
    }
    static MediaSources read(JsonObject packet) {
        var apps = new LinkedHashMap<String, Source>();
        var values = packet.getAsJsonArray("apps");
        if (values == null || values.size() > 64) throw new IllegalArgumentException("Invalid media sources");
        for (var value : values) {
            var item = value.getAsJsonObject();
            String id = cleanId(item.get("id").getAsString());
            if (!id.isBlank()) apps.putIfAbsent(id, new Source(id, item.has("playing") && item.get("playing").getAsBoolean()));
        }
        return new MediaSources(List.copyOf(apps.values()), packet.has("activeId") ? packet.get("activeId").getAsString() : "");
    }
}
