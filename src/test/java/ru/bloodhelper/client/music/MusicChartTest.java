package ru.bloodhelper.client.music;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

class MusicChartTest {
    @Test void yandexChartKeepsRankOrderAndAllHundredCovers() {
        var rows = new JsonArray();
        for (int i = 1; i <= 105; i++) rows.add(JsonParser.parseString("""
            {"track":{"id":"%d","title":"Track %d","available":true,"durationMs":90000,
             "artists":[{"id":"1","name":"Author"}],"albums":[{"id":"3","coverUri":"avatars.yandex.net/get-music-content/1/album/%%%%"}]}}
            """.formatted(i, i)));
        var chart = new JsonObject(); chart.add("tracks", rows);
        var result = new JsonObject(); result.add("chart", chart);
        var body = new JsonObject(); body.add("result", result);
        var tracks = MusicSearchCatalog.parseChart(Provider.YANDEX, body.toString());
        assertEquals(100, tracks.size()); assertEquals("1:3", tracks.getFirst().id()); assertEquals("100:3", tracks.getLast().id());
        assertEquals("https://avatars.yandex.net/get-music-content/1/album/200x200", tracks.getFirst().cover());
    }
    @Test void spotifyUsesOnlyOfficialWeeklySongsAndCatalogUris() {
        String body = """
            {"chartEntryViewResponses":[
              {"displayChart":{"chartMetadata":{"alias":"ALBUM_GLOBAL_WEEKLY"}},"entries":[]},
              {"displayChart":{"chartMetadata":{"alias":"REGIONAL_GLOBAL_WEEKLY"}},"entries":[
                {"trackMetadata":{"trackName":"Song","trackUri":"spotify:track:1234567890123456789012",
                  "displayImageUri":"https://i.scdn.co/image/0123456789012345678901234567890123456789",
                  "artists":[{"name":"Singer","spotifyUri":"spotify:artist:2234567890123456789012"}]}},
                {"trackMetadata":{"trackName":"Bad","trackUri":"javascript:alert(1)","artists":[]}}
              ]}]}
            """;
        var tracks = MusicSearchCatalog.parseChart(Provider.SPOTIFY, body);
        assertEquals(1, tracks.size()); assertEquals("Singer", tracks.getFirst().artist());
        assertEquals("spotify:artist:2234567890123456789012", tracks.getFirst().artists().getFirst().cover());
        assertFalse(tracks.getFirst().cover().isEmpty());
        assertThrows(RuntimeException.class, () -> MusicSearchCatalog.parseChart(Provider.SPOTIFY, "{}"));
    }
    @Test void artworkDoesNotFollowArbitraryHostsOrCredentials() {
        for (String url : new String[]{"http://i.scdn.co/image/0123456789012345678901234567890123456789",
                "https://i.scdn.co@evil.invalid/image/0123456789012345678901234567890123456789", "file:///etc/passwd"})
            assertEquals("", MusicSearchCatalog.imageUrl(url));
        assertTrue(new MusicSearchResult(Provider.YANDEX, "", Status.READY, java.util.List.of()).chart());
    }
}
