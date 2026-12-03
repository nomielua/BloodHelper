package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

class MusicBackgroundConnectionTest {
    @Test void closingSearchPreventsAPlayerRestart() {
        try (var service = new MusicSearchService(MusicSearchResult.empty(Provider.YANDEX, "song", Status.BACKGROUND_SETUP), null)) {
            var before = service.result();
            service.close();
            service.connectYandex(before);
            assertSame(before, service.result());
        }
    }
    @Test void connectionCannotBeStartedForAnotherProvider() {
        try (var service = new MusicSearchService(MusicSearchResult.empty(Provider.SPOTIFY, "song", Status.BACKGROUND_SETUP), null)) {
            var before = service.result();
            service.connectYandex(before);
            assertSame(before, service.result());
        }
    }
    @Test void returningToSearchCannotRestoreACancelledConnectionAsBusy() {
        try (var service = new MusicSearchService(MusicSearchResult.empty(Provider.YANDEX, "song", Status.CONNECTING), null)) {
            assertEquals(Status.IDLE, service.result().status());
            assertEquals("song", service.result().query());
        }
    }
}
