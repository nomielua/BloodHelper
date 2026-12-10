package ru.bloodhelper.client.music;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaSourcesTest {
    @Test void catalogDoesNotReplaceTrackArtworkOrClock() {
        var protocol = new MediaProtocol();
        var first = protocol.accept("{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Song\",\"positionMs\":12000}");
        var second = protocol.accept("{\"kind\":\"sources\",\"apps\":[{\"id\":\"Spotify.exe\",\"playing\":true}],\"activeId\":\"Spotify.exe\"}");
        assertSame(first, second); assertEquals(12000, second.positionMs());
        assertEquals("Spotify", protocol.sources().apps().getFirst().label());
        assertTrue(protocol.sources().apps().getFirst().playing()); assertEquals("Spotify.exe", protocol.sources().activeId());
    }
    @Test void duplicateAndInvalidIdsAreRemovedButCaseIsPreserved() {
        var catalog = MediaSources.read(JsonParser.parseString("""
                {"apps":[{"id":"Spotify.exe"},{"id":"Spotify.exe"},{"id":"spotify.exe"},{"id":"bad\\napp"}],"activeId":"Spotify.exe"}
                """).getAsJsonObject());
        assertEquals(2, catalog.apps().size()); assertEquals("Spotify.exe", catalog.apps().getFirst().id());
        assertThrows(UnsupportedOperationException.class, () -> catalog.apps().clear());
        assertEquals("", MediaSources.cleanId("x".repeat(513)));
        assertEquals("", MediaSources.cleanId(null));
    }
    @Test void malformedAndUnboundedCatalogsAreRejected() {
        assertThrows(RuntimeException.class, () -> new MediaProtocol().accept("{\"kind\":\"sources\",\"apps\":{}}"));
        String apps = String.join(",", java.util.Collections.nCopies(65, "{\"id\":\"x\"}"));
        assertThrows(RuntimeException.class, () -> new MediaProtocol().accept("{\"kind\":\"sources\",\"apps\":[" + apps + "]}"));
    }
    @Test void labelsCoverKnownPlayersWithoutRevealingExecutableDirectories() {
        assertEquals("Яндекс Музыка", MediaSources.labelFor("YandexMusic.exe"));
        assertEquals("Яндекс Музыка", MediaSources.labelFor("ru.yandex.desktop.music"));
        assertEquals("Яндекс Музыка RS", MediaSources.labelFor("SpolzerMod.YaMusicRS"));
        assertEquals("Яндекс Музыка RS", MediaSources.labelFor("org.mpris.MediaPlayer2.yamusic_rs"));
        assertEquals("SoundCloud", MediaSources.labelFor("SoundCloud"));
        assertEquals("Player", MediaSources.labelFor("C:\\Users\\Someone\\Music\\Player.exe"));
    }
    @Test void pinningDoesNotEnableModuleAndRepeatedChoiceIsIdempotent() {
        try (var service = new MediaService()) {
            long initial = service.snapshot().revision();
            service.setPreferredSource("Spotify.exe");
            assertEquals("Spotify.exe", service.preferredSource()); assertFalse(service.isEnabled());
            assertTrue(service.snapshot().revision() > initial); assertFalse(service.snapshot().available());
            var snapshot = service.snapshot(); service.setPreferredSource("Spotify.exe"); assertSame(snapshot, service.snapshot());
            service.setPreferredSource(""); assertEquals("", service.preferredSource());
            service.close(); service.setPreferredSource("YandexMusic.exe"); assertEquals("", service.preferredSource());
        }
    }

    @Test void offlineEditionEnablesSystemDetectionOnSupportedPlatforms() {
        for (var platform : MediaBridgePlatform.values()) {
            try (var service = new MediaService(platform)) {
                assertEquals(platform != MediaBridgePlatform.UNSUPPORTED, service.isSupported());
                assertEquals("", service.preferredSource());
                service.setPreferredSource(LocalMusicController.SOURCE);
                assertTrue(service.localSelected());
                service.setPreferredSource("SpolzerMod.YaMusicRS");
                assertFalse(service.localSelected());
                assertEquals("SpolzerMod.YaMusicRS", service.preferredSource());
            }
        }
    }
}
