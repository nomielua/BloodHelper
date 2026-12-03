package ru.bloodhelper.client.music;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

/** Only public Yandex track metadata is requested; no cookies or account tokens are read. */
public final class MusicSearchCatalog {
    private MusicSearchCatalog() {}
    public static URI chart(Provider provider) {
        return URI.create(provider == Provider.YANDEX ? "https://api.music.yandex.net/landing3/chart"
                : "https://charts-spotify-com-service.spotify.com/public/v0/charts");
    }
    public static URI yandexSearch(String query) {
        return URI.create("https://api.music.yandex.net/search?type=track&page=0&text="
                + URLEncoder.encode(cleanQuery(query), StandardCharsets.UTF_8));
    }
    public static URI yandexTrack(String id, boolean application) {
        if (id == null || !id.matches("[0-9]{1,20}:[0-9]{1,20}")) throw new IllegalArgumentException("Invalid track id");
        String[] parts = id.split(":");
        return URI.create((application ? "yandexmusic://" : "https://music.yandex.ru/") + "album/" + parts[1] + "/track/" + parts[0]);
    }
    public static URI yandexArtistTracks(Artist artist, int page) {
        if (artist == null || !artist.id().matches("[0-9]{1,20}") || page < 0 || page > 1000) throw new IllegalArgumentException("Invalid artist/page");
        return URI.create("https://api.music.yandex.net/artists/" + artist.id() + "/tracks?page=" + page + "&page-size=20");
    }
    public static String artistCover(String value) {
        if (value == null || !value.matches("avatars\\.yandex\\.net/get-music-content/[a-zA-Z0-9._/-]+/%%")) return "";
        return "https://" + value.replace("%%", "200x200");
    }
    public static String spotifyArtistQuery(Artist artist) {
        return "artist:\"" + cleanQuery(artist.name()).replace('"', ' ').replace('\\', ' ').strip() + "\"";
    }
    public static MusicSearchResult parseArtistTracks(String body, Artist artist, int page) {
        JsonObject result = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("result");
        if (result == null || !result.has("tracks") || !result.get("tracks").isJsonArray()) throw new IllegalArgumentException("Missing artist tracks");
        var tracks = parseTracks(result.getAsJsonArray("tracks"));
        int total = result.getAsJsonObject("pager").get("total").getAsInt();
        return new MusicSearchResult(Provider.YANDEX, artist.name(), tracks.isEmpty() ? Status.EMPTY : Status.READY,
                tracks, artist, page, Math.max(0, total));
    }
    public static List<Track> parseYandex(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (!root.has("result") || !root.get("result").isJsonObject()) throw new IllegalArgumentException("Missing search result");
        JsonObject result = root.getAsJsonObject("result");
        if (!result.has("tracks")) return List.of();
        JsonArray tracks = result.getAsJsonObject("tracks").getAsJsonArray("results");
        if (tracks == null) throw new IllegalArgumentException("Missing tracks");
        return parseTracks(tracks);
    }
    public static List<Track> parseChart(Provider provider, String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (provider == Provider.YANDEX) {
            var rows = root.getAsJsonObject("result").getAsJsonObject("chart").getAsJsonArray("tracks");
            var tracks = new JsonArray();
            for (var row : rows) if (row.isJsonObject() && row.getAsJsonObject().has("track")) tracks.add(row.getAsJsonObject().get("track"));
            return parseTracks(tracks, 100);
        }
        // Spotify's official public feed exposes 50 weekly songs; never mix albums or invent ranks 51–100.
        for (var item : root.getAsJsonArray("chartEntryViewResponses")) {
            var chart = item.getAsJsonObject();
            if (!"REGIONAL_GLOBAL_WEEKLY".equals(string(chart.getAsJsonObject("displayChart").getAsJsonObject("chartMetadata"), "alias"))) continue;
            var tracks = new LinkedHashMap<String, Track>();
            for (var entry : chart.getAsJsonArray("entries")) {
                try {
                    var metadata = entry.getAsJsonObject().getAsJsonObject("trackMetadata");
                    String id = string(metadata, "trackUri"), title = string(metadata, "trackName");
                    if (!id.matches("spotify:track:[A-Za-z0-9]{22}") || title.isBlank()) continue;
                    var artists = new ArrayList<Artist>();
                    for (var person : metadata.getAsJsonArray("artists")) {
                        var a = person.getAsJsonObject(); String uri = string(a, "spotifyUri"), name = string(a, "name");
                        if (!name.isBlank()) artists.add(new Artist(uri.matches("spotify:artist:[A-Za-z0-9]{22}") ? uri : "", name,
                                uri.matches("spotify:artist:[A-Za-z0-9]{22}") ? uri : ""));
                    }
                    if (artists.isEmpty()) continue;
                    String names = String.join(", ", artists.stream().map(Artist::name).toList());
                    tracks.putIfAbsent(id, new Track(id, title, names, 0, true, artists, imageUrl(string(metadata, "displayImageUri"))));
                    if (tracks.size() == 50) break;
                } catch (RuntimeException invalidRow) { }
            }
            return List.copyOf(tracks.values());
        }
        throw new IllegalArgumentException("Missing Spotify song chart");
    }
    public static String imageUrl(String value) {
        if (value == null) return "";
        return value.matches("https://avatars\\.yandex\\.net/get-music-content/[a-zA-Z0-9._/-]+/200x200")
                || value.matches("https://i\\.scdn\\.co/image/[a-f0-9]{40}") ? value : "";
    }
    private static List<Track> parseTracks(JsonArray tracks) { return parseTracks(tracks, 20); }
    private static List<Track> parseTracks(JsonArray tracks, int limit) {
        var found = new LinkedHashMap<String, Track>();
        for (JsonElement element : tracks) {
            if (found.size() >= limit) break;
            try {
                JsonObject track = element.getAsJsonObject();
                String id = string(track, "id"), title = string(track, "title"), version = string(track, "version");
                JsonArray albums = track.getAsJsonArray("albums"), artists = track.getAsJsonArray("artists");
                if (title.isBlank() || albums == null || albums.isEmpty() || artists == null) continue;
                String key = id + ":" + string(albums.get(0).getAsJsonObject(), "id");
                yandexTrack(key, false); // Reject any non-catalog URI components.
                var names = new ArrayList<String>(); var people = new ArrayList<Artist>();
                for (JsonElement artist : artists) {
                    JsonObject person = artist.getAsJsonObject();
                    String name = string(person, "name"), artistId = string(person, "id");
                    if (!name.isBlank()) {
                        names.add(name);
                        if (artistId.matches("[0-9]{1,20}")) {
                            String cover = person.has("cover") && person.get("cover").isJsonObject() ? string(person.getAsJsonObject("cover"), "uri") : "";
                            people.add(new Artist(artistId, name, artistCover(cover)));
                        }
                    }
                    if (names.size() >= 12) break;
                }
                if (names.isEmpty()) continue;
                if (!version.isBlank()) title += " (" + version + ")";
                long duration = track.has("durationMs") ? Math.clamp(track.get("durationMs").getAsLong(), 0, 86_400_000L) : 0;
                boolean available = track.has("available") && track.get("available").getAsBoolean();
                String cover = artistCover(string(track, "coverUri"));
                if (cover.isEmpty()) cover = artistCover(string(albums.get(0).getAsJsonObject(), "coverUri"));
                found.putIfAbsent(key, new Track(key, text(title), text(String.join(", ", names)), duration, available, people, cover));
            } catch (RuntimeException invalidRow) { /* A malformed row cannot become an actionable result. */ }
        }
        return List.copyOf(found.values());
    }
    static String string(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull() ? text(object.get(key).getAsString()) : "";
    }
    static String text(String value) { return value.replaceAll("[\\p{Cntrl}]", " ").strip().codePoints().limit(300)
            .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString(); }
}
