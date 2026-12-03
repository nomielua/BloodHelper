package ru.bloodhelper.client.music;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

class MusicSearchCatalogTest {
    private static final String ROW = """
        {"id":"123","title":"Song","version":"Live","artists":[{"id":11,"name":"One","cover":{"uri":"avatars.yandex.net/get-music-content/42/artist.p.11/%%"}},{"id":22,"name":"Two"}],
         "albums":[{"id":"456"}],"durationMs":198000,"available":true}
        """;
    private static String response(String rows) { return "{\"result\":{\"tracks\":{\"results\":[" + rows + "]}}}"; }
    @Test void catalogPreservesVersionCollaboratorsAndUnavailableState() {
        var row = MusicSearchCatalog.parseYandex(response(ROW)).getFirst();
        assertEquals("Song (Live)", row.title()); assertEquals("One, Two", row.artist());
        assertEquals(198000, row.durationMs()); assertTrue(row.available());
        assertEquals("yandexmusic://album/456/track/123", MusicSearchCatalog.yandexTrack(row.id(), true).toString());
        assertFalse(MusicSearchCatalog.parseYandex(response(ROW.replace("true", "false"))).getFirst().available());
    }
    @Test void externalDataCannotBecomeAnArbitraryLaunchUri() {
        for (String id : new String[]{"123:456&run=calc", "javascript:alert(1)", "1/../../x:2", "1:2\n", "", "1:2:3"})
            assertThrows(IllegalArgumentException.class, () -> MusicSearchCatalog.yandexTrack(id, true));
        assertTrue(MusicSearchCatalog.parseYandex(response(ROW.replace("\"123\"", "\"https://example.com\""))).isEmpty());
        assertEquals("https://music.yandex.ru/album/456/track/123", MusicSearchCatalog.yandexTrack("123:456", false).toString());
    }
    @Test void partialBrokenRowsCannotDiscardOtherResultsAndDuplicatesAreRemoved() {
        var result = MusicSearchCatalog.parseYandex(response("{},null," + ROW + "," + ROW));
        assertEquals(1, result.size());
        assertThrows(UnsupportedOperationException.class, () -> result.clear());
    }
    @Test void errorsAreNotReportedAsAnEmptySuccessfulSearch() {
        assertTrue(MusicSearchCatalog.parseYandex("{\"result\":{\"text\":\"absent\"}}").isEmpty());
        assertThrows(RuntimeException.class, () -> MusicSearchCatalog.parseYandex("{\"error\":{\"name\":\"error\"}}"));
        assertThrows(RuntimeException.class, () -> MusicSearchCatalog.parseYandex("{\"result\":{\"tracks\":{}}}"));
    }
    @Test void queryCannotInjectParametersOrSplitSupplementaryCharacters() {
        var uri = MusicSearchCatalog.yandexSearch("  A&B? #тест  ");
        assertEquals("api.music.yandex.net", uri.getHost());
        assertTrue(uri.toString().contains("text=A%26B%3F+%23%D1%82%D0%B5%D1%81%D1%82"));
        assertEquals("x".repeat(119) + "🎵", cleanQuery("x".repeat(119) + "🎵more"));
        assertEquals("a b", cleanQuery("a\nb"));
    }
    @Test void closedSearchNeverStartsBackgroundRequests() {
        try (var service = new MusicSearchService()) {
            service.close(); service.search(Provider.YANDEX, "test"); assertEquals(Status.IDLE, service.result().status());
        }
    }
    @Test void collaboratorProfilesKeepTheirOwnIdentityAndPhoto() {
        var row = MusicSearchCatalog.parseYandex(response(ROW)).getFirst();
        assertEquals(2, row.artists().size());
        var artist = row.artists().getFirst();
        assertEquals("11", artist.id()); assertEquals("One", artist.name());
        assertEquals("https://avatars.yandex.net/get-music-content/42/artist.p.11/200x200", artist.cover());
        assertEquals("https://api.music.yandex.net/artists/11/tracks?page=1&page-size=20", MusicSearchCatalog.yandexArtistTracks(artist, 1).toString());
        assertThrows(IllegalArgumentException.class, () -> MusicSearchCatalog.yandexArtistTracks(artist, -1));
        assertEquals("", MusicSearchCatalog.artistCover("evil.invalid/get-music-content/42/%%"));
        assertEquals("", MusicSearchCatalog.artistCover("avatars.yandex.net@evil.invalid/get-music-content/42/%%"));
    }
    @Test void artistPagesUseServerTotalAndPreserveProfileWhenReturning() {
        var artist = new Artist("11", "One", "");
        var result = MusicSearchCatalog.parseArtistTracks("{\"result\":{\"pager\":{\"total\":118},\"tracks\":[" + ROW + "]}}", artist, 2);
        assertEquals(118, result.total()); assertEquals(2, result.page()); assertEquals(artist, result.artist());
        try (var reopened = new MusicSearchService(result, null)) {
            assertEquals(result, reopened.result());
            reopened.reset(Provider.YANDEX, "new query");
            assertNull(reopened.result().artist()); assertTrue(reopened.result().tracks().isEmpty());
        }
    }
    @Test void suspendedRequestsAreNotRestoredAsPermanentlyLoading() {
        var loading = MusicSearchResult.empty(Provider.YANDEX, "query", Status.LOADING);
        try (var reopened = new MusicSearchService(loading, null)) {
            assertEquals(Status.IDLE, reopened.result().status()); assertEquals("query", reopened.result().query());
        }
    }
    @Test void jpegPortraitIsConvertedToThePngRequiredByMinecraft() throws Exception {
        var picture = new java.awt.image.BufferedImage(20, 30, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var bytes = new java.io.ByteArrayOutputStream();
        assertTrue(javax.imageio.ImageIO.write(picture, "jpeg", bytes));
        byte[] converted = MusicSearchService.smallPng(bytes.toByteArray());
        assertNotNull(converted);
        assertArrayEquals(new byte[]{(byte)137,80,78,71,13,10,26,10}, java.util.Arrays.copyOf(converted,8));
        var decoded = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(converted));
        assertEquals(20, decoded.getWidth()); assertEquals(30, decoded.getHeight());
    }
    @Test void servicePortraitIsDownscaledBeforeNativeUpload() throws Exception {
        var picture = new java.awt.image.BufferedImage(640, 960, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var bytes = new java.io.ByteArrayOutputStream(); javax.imageio.ImageIO.write(picture, "jpeg", bytes);
        byte[] png = MusicSearchService.smallPng(bytes.toByteArray());
        assertNotNull(png);
        var decoded = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        assertEquals(213, decoded.getWidth()); assertEquals(320, decoded.getHeight());
    }
    @Test void oversizedOrInvalidPortraitNeverReachesNativeDecoder() throws Exception {
        assertNull(MusicSearchService.smallPng(new byte[]{1,2,3}));
        var picture = new java.awt.image.BufferedImage(2049, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var bytes = new java.io.ByteArrayOutputStream(); javax.imageio.ImageIO.write(picture, "png", bytes);
        assertNull(MusicSearchService.smallPng(bytes.toByteArray()));
    }
}
