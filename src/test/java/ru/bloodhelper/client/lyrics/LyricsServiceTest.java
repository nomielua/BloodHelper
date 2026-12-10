package ru.bloodhelper.client.lyrics;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.music.MediaSnapshot;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Flow;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class LyricsServiceTest {
    @Test void expandedPlayerKeepsExternalTrackLyricsOffline() {
        try (var service = new LyricsService()) {
            var settings = new ClientConfig.MusicSettings();
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            var sample = new MediaSnapshot("Track", "Artist", 0, 30_000, true, null, 1);
            service.update(sample, settings, true);
            service.findAlternatives();
            assertEquals(LyricsService.Status.DISABLED, service.status());
            assertTrue(service.displayLines().isEmpty());
            assertFalse(service.alternativesLoading());
        }
    }

    @Test void expandedPlayerLoadsLyricsWithoutChangingDisabledIslandLyricsPreference() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":30,\"syncedLyrics\":\"[00:00]First\\n[00:02]Next\"}"));
        try (var service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true;
            settings.lyricsMode = "OFF"; settings.lyricsSource = "LRCLIB";
            var sample = new MediaSnapshot("Song", "Artist", 0, 30_000, true, null, 1);
            service.update(sample, settings); assertEquals(0, http.requests.size());
            service.update(sample, settings, true);
            assertEquals(LyricsService.Status.READY, service.status());
            assertEquals(2, service.lines(settings).size()); assertEquals("OFF", settings.lyricsMode);
            service.update(sample, settings, false); assertEquals(LyricsService.Status.DISABLED, service.status());
            assertEquals("OFF", settings.lyricsMode);
        }
    }

    @Test void negativeUserOffsetDelaysZeroCueAndCountdownUntilItsActualStart() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, """
                {"trackName":"Song","artistName":"Artist","duration":30,
                 "syncedLyrics":"[00:00]¡Ahora!\\n[00:02]Next"}
                """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            settings.lyricOffsetMs = -500;
            service.update(new MediaSnapshot("Song", "Artist", 0, 30_000, true, null, 1), settings);
            assertEquals("", service.currentLine(0, settings));
            assertEquals(1, service.countdownSeconds(0, settings));
            assertEquals("", service.currentLine(499, settings));
            assertEquals("¡Ahora!", service.currentLine(500, settings));
            assertEquals(.5, service.lineProgress(1500, settings));
            assertEquals("Next", service.currentLine(2500, settings));
        }
    }

    @Test void fileAndUserOffsetsCombineWithoutDiscardingEarlierCuesOrTranslations() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, """
                {"trackName":"Song","artistName":"Artist","duration":30,
                 "syncedLyrics":"[offset:+2000]\\n[00:00]Antes\\n[00:01]Ahora\\n[00:01]Now\\n[00:03]Luego"}
                """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 30_000, true, null, 1), settings);
            assertEquals("Ahora / Now", service.currentLine(0, settings));
            settings.lyricOffsetMs = -2000;
            assertEquals("Antes", service.currentLine(0, settings), "User delay can undo the file offset");
            assertEquals("Ahora / Now", service.currentLine(1000, settings));
            assertEquals("Luego", service.currentLine(3000, settings));
        }
    }

    @Test void canonicalUnicodeAndCurlyApostrophesMatchWithoutDiscardingAccents() {
        var results = JsonParser.parseString("""
                [{"trackName":"Mañana, don’t stop!","artistName":"José","duration":180,
                  "syncedLyrics":"[00:01]¡Corazón! / Heart"}]
                """);
        assertEquals("¡Corazón! / Heart", LyricsService.selectSearchResult(results,
                "Man\u0303ana, don't stop!", "Jose\u0301", 180_000).getFirst().text());
        assertTrue(LyricsService.selectSearchResult(results, "Manana, don't stop!", "Jose", 180_000).isEmpty());
    }

    @Test void searchDoesNotSubstituteAnotherEditOrAnUnknownDurationForKnownPlayback() {
        var results = JsonParser.parseString("""
                [{"trackName":"Song","artistName":"Artist","duration":186,
                  "syncedLyrics":"[00:10]Different intro"}]
                """);
        assertTrue(LyricsService.selectSearchResult(results, "Song", "Artist", 180_000).isEmpty());
        var missingDuration = JsonParser.parseString("""
                [{"trackName":"Song","artistName":"Artist","syncedLyrics":"[00:10]Unknown edit"}]
                """);
        assertTrue(LyricsService.selectSearchResult(missingDuration, "Song", "Artist", 180_000).isEmpty());
    }

    @Test void exactResponseIsValidatedBeforeDisplayingOrCachingLyrics() {
        FakeHttp http = new FakeHttp(request -> request.uri().getPath().equals("/api/get")
                ? new Reply(200, """
                    {"trackName":"Song","artistName":"Artist","duration":186,
                     "syncedLyrics":"[00:01]Wrong edit"}
                    """) : new Reply(200, """
                    [{"trackName":"Song","artistName":"Artist","duration":180,
                      "syncedLyrics":"[00:01]Right edit"}]
                    """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 1200, 180_000, true, null, 1), settings);
            assertEquals("Right edit", service.currentLine(1200, settings));
            assertEquals(2, http.requests.size());
        }
    }

    @Test void unknownPlaybackDurationDoesNotLetExactLookupChooseBetweenEdits() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, """
                [{"trackName":"Song","artistName":"Artist","duration":180,"syncedLyrics":"[00:01]Studio"},
                 {"trackName":"Song","artistName":"Artist","duration":186,"syncedLyrics":"[00:07]Edit"}]
                """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 0, true, null, 1), settings);
            assertEquals(LyricsService.Status.NOT_FOUND, service.status());
            assertEquals(1, http.requests.size());
            assertEquals("/api/search", http.requests.getFirst().uri().getPath());
        }
    }

    @Test void exactIdentityMismatchFallsBackEvenWhenItsDurationMatches() {
        FakeHttp http = new FakeHttp(request -> request.uri().getPath().equals("/api/get")
                ? new Reply(200, """
                    {"trackName":"Other song","artistName":"Artist","duration":180,"syncedLyrics":"[00:01]Wrong"}
                    """) : new Reply(200, "[]"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1), settings);
            assertEquals(LyricsService.Status.NOT_FOUND, service.status());
            assertEquals(3, http.requests.size());
        }
    }

    @Test void knownDurationUsesTwoSecondToleranceAndRequestsKeepFractionalSeconds() {
        var result = JsonParser.parseString("""
                [{"trackName":"Song","artistName":"Artist","duration":182.5,"syncedLyrics":"[00:01]Line"}]
                """);
        assertFalse(LyricsService.selectSearchResult(result, "Song", "Artist", 180_500).isEmpty());
        assertTrue(LyricsService.selectSearchResult(result, "Song", "Artist", 180_499).isEmpty());
        FakeHttp http = new FakeHttp(request -> new Reply(404, "{}"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 180_500, true, null, 1), settings);
            assertTrue(http.requests.getFirst().uri().getRawQuery().endsWith("duration=180.5"));
        }
    }

    @Test void responseLimitAndMissCacheRemainBoundedWithNoPerTickRetries() {
        FakeHttp oversized = new FakeHttp(request -> new Reply(200, "x".repeat(1_048_577)));
        var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
        settings.enabled = true;
        settings.lyricsMode = "ISLAND";
        try (LyricsService service = new LyricsService(oversized)) {
            var song = new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1);
            service.update(song, settings);
            assertEquals(LyricsService.Status.ERROR, service.status());
            for (int i = 0; i < 100; i++) service.update(song, settings);
            assertEquals(1, oversized.requests.size());
        }
        FakeHttp misses = new FakeHttp(request -> new Reply(200, "[]"));
        try (LyricsService service = new LyricsService(misses)) {
            for (int i = 0; i < 65; i++)
                service.update(new MediaSnapshot("Song " + i, "", 0, 180_000, true, null, 1), settings);
            assertEquals(65, misses.requests.size());
            service.update(new MediaSnapshot("Song 1", "", 0, 180_000, true, null, 1), settings);
            assertEquals(65, misses.requests.size(), "Recent miss remains cached");
            service.update(new MediaSnapshot("Song 0", "", 0, 180_000, true, null, 1), settings);
            assertEquals(66, misses.requests.size(), "Oldest of 65 misses was evicted");
        }
    }

    @Test void blankArtistUsesSearchWithoutInvalidExactRequest() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, """
                [{"trackName":"Example","artistName":"Singer","duration":180,
                  "syncedLyrics":"[00:01]The right line"}]
                """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Example", "", 1200, 180_000, true, null, 1), settings);
            assertEquals(LyricsService.Status.READY, service.status());
            assertEquals("The right line", service.currentLine(1200, settings));
            assertEquals(1, http.requests.size());
            assertEquals("/api/search", http.requests.getFirst().uri().getPath());
            assertEquals("q=Example", http.requests.getFirst().uri().getRawQuery());
        }
    }

    @Test void exactMissFallsBackButRejectsWrongArtistsAndWrongDuration() {
        FakeHttp http = new FakeHttp(request -> request.uri().getPath().equals("/api/get")
                ? new Reply(404, "{}") : new Reply(200, """
                [{"trackName":"Example","artistName":"Other","duration":180,"syncedLyrics":"[00:01]Wrong artist"},
                 {"trackName":"Example","artistName":"Singer","duration":240,"syncedLyrics":"[00:01]Wrong version"},
                 {"trackName":"Example","artistName":"Singer","duration":180,"syncedLyrics":"[00:01]Correct"}]
                """));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Example", "Singer", 1200, 180_000, true, null, 1), settings);
            assertEquals("Correct", service.currentLine(1200, settings));
            assertEquals(List.of("/api/get", "/api/search"), http.requests.stream().map(r -> r.uri().getPath()).toList());
        }
    }

    @Test void ambiguousTitleOnlySearchDoesNotSelectAnArbitraryPerformer() {
        var results = JsonParser.parseString("""
                [{"trackName":"Example","artistName":"First","duration":180,"syncedLyrics":"[00:01]First"},
                 {"trackName":"Example","artistName":"Second","duration":180.5,"syncedLyrics":"[00:01]Second"}]
                """);
        assertTrue(LyricsService.selectSearchResult(results, "Example", "", 180_000).isEmpty());
        assertTrue(LyricsService.selectSearchResult(results, "Example", "", 0).isEmpty());
    }

    @Test void disabledLyricsMakeNoRequestAndMissesAreCachedAcrossTrackChanges() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, "[]"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            settings.lyricsMode = "OFF";
            MediaSnapshot song = new MediaSnapshot("Example", "", 0, 180_000, true, null, 1);
            service.update(song, settings);
            assertTrue(http.requests.isEmpty());
            settings.lyricsMode = "ISLAND";
            service.update(song, settings);
            assertEquals(LyricsService.Status.NOT_FOUND, service.status());
            service.update(MediaSnapshot.empty(), settings);
            service.update(song, settings);
            assertEquals(1, http.requests.size());
            assertEquals(LyricsService.Status.NOT_FOUND, service.status());
        }
    }

    @Test void introCountdownUsesFirstNonblankCueAndRespectsOffsetWithoutCountingBetweenLines() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":30,\"syncedLyrics\":\"[00:00]\\n[00:10]First\\n[00:12]\\n[00:20]Second\"}"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 30_000, false, null, 1), settings);
            assertEquals(0, service.countdownSeconds(6999, settings));
            assertEquals(3, service.countdownSeconds(7000, settings));
            assertEquals(2, service.countdownSeconds(8000, settings));
            assertEquals(1, service.countdownSeconds(9999, settings));
            assertEquals(0, service.countdownSeconds(10_000, settings));
            assertEquals("First", service.currentLine(10_000, settings));
            assertEquals("", service.currentLine(12_000, settings));
            assertEquals(0, service.countdownSeconds(19_000, settings));
            settings.lyricOffsetMs = 500;
            assertEquals(3, service.countdownSeconds(6500, settings));
            assertEquals("First", service.currentLine(9500, settings));
            settings.enabled = false;
            assertEquals(0, service.countdownSeconds(6500, settings));
        }
    }

    @Test void longLinesDoNotInventWordTimesOrCutTheLastCueAfterSixSeconds() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":40,\"syncedLyrics\":\"[00:10]one two three four five six seven eight\\n[00:20]Last line\"}"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            settings.splitLyrics = true;
            service.update(new MediaSnapshot("Song", "Artist", 0, 40_000, true, null, 1), settings);
            assertEquals("one two three four five six seven eight", service.currentLine(19_000, settings));
            assertEquals(2, service.lines(settings).size());
            assertEquals(.5, service.lineProgress(15_000, settings));
            assertEquals("Last line", service.currentLine(39_999, settings));
            assertEquals("", service.currentLine(40_000, settings));
            // A backwards seek returns the actual earlier cue immediately.
            assertEquals("one two three four five six seven eight", service.currentLine(10_000, settings));
        }
    }

    @Test void sameArtistAndTitleWithDifferentDurationDoNotReuseTheWrongVersion() {
        FakeHttp http = new FakeHttp(request -> new Reply(200, request.uri().getRawQuery().contains("duration=180")
                ? "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:01]Studio\"}"
                : "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":210,\"syncedLyrics\":\"[00:03]Live\"}"));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings();
            settings.lyricsSource = "LRCLIB";
            settings.enabled = true;
            settings.lyricsMode = "ISLAND";
            service.update(new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1), settings);
            assertEquals("Studio", service.currentLine(1500, settings));
            service.update(new MediaSnapshot("Song", "Artist", 0, 210_000, true, null, 2), settings);
            assertEquals("", service.currentLine(1500, settings));
            assertEquals("Live", service.currentLine(3500, settings));
            assertEquals(2, http.requests.size());
        }
    }

    @Test void autoFallsBackOnMissOrOutageAndUsesRealKugouTimestamps() {
        for (int primaryStatus : new int[]{404, 503}) {
            FakeHttp http = new FakeHttp(request -> request.uri().getHost().equals("lrclib.net")
                    ? new Reply(primaryStatus, "{}") : request.uri().getPath().equals("/search")
                    ? new Reply(200, kugouCandidates()) : new Reply(200, kugouContent("[00:01.50]First\n[00:03.00]Second")));
            try (LyricsService service = new LyricsService(http)) {
                var settings = new ClientConfig.MusicSettings(); settings.enabled = true;
                service.update(new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1), settings);
                assertEquals(LyricsService.Status.READY, service.status()); assertEquals("KuGou", service.source());
                assertEquals("", service.currentLine(1499, settings)); assertEquals("First", service.currentLine(1500, settings));
                assertEquals("Second", service.currentLine(3000, settings));
                assertTrue(http.requests.stream().allMatch(r -> r.uri().getScheme().equals("https")));
                assertTrue(http.requests.stream().anyMatch(r -> r.uri().getQuery().contains("fmt=lrc")));
            }
        }
    }
    @Test void sourceSwitchAndRetryBypassPreviousCacheButOffMakesNoRequests() {
        FakeHttp http = new FakeHttp(request -> request.uri().getHost().equals("lrclib.net")
                ? new Reply(200, "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:01]Primary\"}")
                : request.uri().getPath().equals("/search") ? new Reply(200, kugouCandidates()) : new Reply(200, kugouContent("[00:02]Alternative")));
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); var track = new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1);
            service.update(track, settings); assertTrue(http.requests.isEmpty());
            settings.enabled = true; service.update(track, settings); assertEquals("LRCLIB",service.source()); assertEquals(1,http.requests.size());
            settings.lyricsSource = "KUGOU"; service.update(track, settings); assertEquals("KuGou",service.source()); assertEquals("Alternative",service.currentLine(2000,settings));
            int count = http.requests.size(); service.update(track,settings); assertEquals(count,http.requests.size());
            service.retry(); service.update(track,settings); assertEquals(count+3,http.requests.size(), "Search, word-timed KRC attempt, then LRC fallback");
            settings.lyricsMode="OFF"; service.update(track,settings); assertEquals(LyricsService.Status.DISABLED,service.status());
        }
    }
    @Test void kugouRejectsWrongPerformersVersionsUnknownLengthsAndPlainText() {
        var json=JsonParser.parseString(kugouCandidates());
        assertEquals(1,LyricsService.selectKugouCandidates(json,"Song","Artist",180_000).size());
        assertTrue(LyricsService.selectKugouCandidates(json,"Song","Other",180_000).isEmpty());
        assertTrue(LyricsService.selectKugouCandidates(json,"Song (Live)","Artist",180_000).isEmpty());
        assertTrue(LyricsService.selectKugouCandidates(json,"Song","Artist",186_000).isEmpty());
        assertTrue(LyricsService.selectKugouCandidates(json,"Song","Artist",0).isEmpty());
        assertTrue(LyricsService.parseKugou(JsonParser.parseString(kugouContent("Plain text without timestamps"))).isEmpty());
        assertTrue(LyricsService.parseKugou(JsonParser.parseString("{\"content\":\"!invalid-base64!\"}")).isEmpty());
    }
    @Test void collaborationSeparatorsAndOrderDoNotHideAnOtherwiseExactMatch() {
        var json=JsonParser.parseString(kugouCandidates().replace("Artist","First、Second"));
        assertEquals(1,LyricsService.selectKugouCandidates(json,"Song","Second, First",180_000).size());
        assertTrue(LyricsService.selectKugouCandidates(json,"Song","First",180_000).isEmpty());
        var lrc=JsonParser.parseString("[{\"trackName\":\"Song\",\"artistName\":\"First & Second\",\"duration\":180,\"syncedLyrics\":\"[00:01]Line\"}]");
        assertEquals(1,LyricsService.selectSearchResult(lrc,"Song","Second, First",180_000).size());
    }
    private static String kugouCandidates() {
        return "{\"candidates\":[{\"song\":\"Song\",\"singer\":\"Artist\",\"duration\":180000,\"id\":\"123\",\"accesskey\":\"PUBLIC123\"}]}";
    }
    @Test void changingTrackCancelsOutstandingFallbackAndNeverPublishesOldLyrics() {
        CompletableFuture<HttpResponse<Object>> delayed = new CompletableFuture<>();
        FakeHttp http = new FakeHttp(request -> request.uri().getHost().equals("lrclib.net")
                ? request.uri().getQuery().contains("New")
                    ? new Reply(200, "{\"trackName\":\"New\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:01]New line\"}")
                    : new Reply(404, "{}")
                : new Reply(200, kugouCandidates())) {
            @SuppressWarnings({"unchecked", "rawtypes"})
            @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
                if (request.uri().getPath().equals("/download")) return (CompletableFuture) delayed;
                return super.sendAsync(request, handler);
            }
        };
        try (LyricsService service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true;
            service.update(new MediaSnapshot("Song", "Artist", 0, 180_000, true, null, 1), settings);
            assertEquals(LyricsService.Status.LOADING, service.status());
            service.update(new MediaSnapshot("New", "Artist", 0, 180_000, true, null, 2), settings);
            assertTrue(delayed.isCancelled());
            assertEquals("LRCLIB", service.source()); assertEquals("New line", service.currentLine(1200, settings));
        }
    }
    private static String kugouContent(String text) {
        return "{\"content\":\"" + java.util.Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\"}";
    }

    @Test void explicitGuestCreditsCanMoveBetweenTitleAndArtistWithoutLosingVersions() {
        var result=JsonParser.parseString("[{\"trackName\":\"Песня\",\"artistName\":\"Первый & Второй\",\"duration\":180,\"syncedLyrics\":\"[00:01]Line\"}]");
        assertEquals(1,LyricsService.selectSearchResult(result,"Песня (feat. Второй)","Первый",180_000).size());
        assertTrue(LyricsService.selectSearchResult(result,"Песня (Live) (feat. Второй)","Первый",180_000).isEmpty());
        assertTrue(LyricsService.selectSearchResult(result,"Песня","Первый",180_000).isEmpty());
        assertEquals("Первый; Второй",LyricsIdentity.track("Песня (feat. Второй)","Первый; Второй").artist());
        assertFalse(LyricsIdentity.matches("Песня (feat. Второй)","","Песня","Первый"));
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        FakeHttp http=new FakeHttp(request->new Reply(200,"{\"trackName\":\"Песня\",\"artistName\":\"Первый; Второй\",\"duration\":180,\"syncedLyrics\":\"[00:01]Line\"}"));
        try(var service=new LyricsService(http)) {
            service.update(new MediaSnapshot("Песня (feat. Второй)","Первый",0,180_000,true,null,1),settings);
            assertEquals(LyricsService.Status.READY,service.status());
            assertTrue(http.requests.getFirst().uri().getQuery().startsWith("track_name=Песня&artist_name=Первый;+Второй"));
        }
    }

    @Test void structuredSearchRecoversAResultOutsideTheFreeTextTopTwenty() {
        FakeHttp http=new FakeHttp(request -> new Reply(200,request.uri().getPath().equals("/api/search") && request.uri().getQuery().startsWith("track_name=")
                ? "[{\"trackName\":\"sH1pu4Ka!\",\"artistName\":\"МЭЙБИ БЭЙБИ\",\"duration\":172.8,\"syncedLyrics\":\"[00:00.61]Synthetic fixture line\"}]" : "[]"));
        try(var service=new LyricsService(http)) {
            var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
            service.update(new MediaSnapshot("sH1pu4Ka!","Мэйби Бэйби",0,172_800,true,null,1),settings);
            assertEquals(LyricsService.Status.READY,service.status());
            assertEquals(610,service.firstCueMs());
            assertEquals(3,http.requests.size());
        }
    }

    @Test void plainOnlyAndRateLimitedAreDifferentStatesAndNeverInventCues() {
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        for(boolean rateLimit:new boolean[]{false,true}) {
            FakeHttp http=new FakeHttp(request->new Reply(rateLimit?429:200,
                    request.uri().getPath().equals("/api/get") ? "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"plainLyrics\":\"Plain lines\"}" : "[]"));
            try(var service=new LyricsService(http)) {
                service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
                assertEquals(rateLimit?LyricsService.Status.ERROR:LyricsService.Status.READY,service.status());
                assertEquals(rateLimit?LyricsService.Issue.RATE_LIMITED:LyricsService.Issue.UNSYNCED,service.issue());
                assertEquals("LRCLIB",service.source());
                assertTrue(service.lines(settings).isEmpty());
            }
        }
    }

    @Test void autoDoesNotWaitForAnUnresponsivePrimaryWhenFallbackAlreadyHasSyncedLyrics() {
        CompletableFuture<HttpResponse<Object>> delayed=new CompletableFuture<>();
        FakeHttp http=new FakeHttp(request->new Reply(200,request.uri().getPath().equals("/search")?kugouCandidates():kugouContent("[00:00.61]Immediate"))) {
            @SuppressWarnings({"unchecked","rawtypes"})
            @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request,HttpResponse.BodyHandler<T> handler) {
                if(request.uri().getHost().equals("lrclib.net")) return (CompletableFuture)delayed;
                return super.sendAsync(request,handler);
            }
        };
        try(var service=new LyricsService(http)) {
            var settings=new ClientConfig.MusicSettings();settings.enabled=true;
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
            assertEquals(LyricsService.Status.READY,service.status());assertEquals("KuGou",service.source());
            assertTrue(delayed.isCancelled());assertEquals(610,service.firstCueMs());
        }
    }

    @Test void matchedRecordsCanBeSelectedAndPersistedWithoutAcceptingAnotherEdit() {
        String late="{\"id\":4897446,\"trackName\":\"Roses\",\"artistName\":\"SAINt JHN\",\"duration\":175,\"syncedLyrics\":\"[00:09.03]Fixture late\"}";
        String early="{\"id\":13534143,\"trackName\":\"Roses\",\"artistName\":\"SAINt JHN\",\"duration\":178,\"syncedLyrics\":\"[00:01.12]Fixture early\"}";
        String wrong="{\"id\":9924227,\"trackName\":\"Roses\",\"artistName\":\"SAINt JHN\",\"duration\":197.28,\"syncedLyrics\":\"[00:29.90]Fixture wrong edit\"}";
        FakeHttp http=new FakeHttp(request->new Reply(200,request.uri().getPath().equals("/api/get/13534143")?early:
                request.uri().getPath().equals("/api/get")?late:"["+early+","+wrong+"]"));
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        var track=new MediaSnapshot("Roses","SAINt JHN",0,176_184,true,null,1);
        try(var service=new LyricsService(http)) {
            service.update(track,settings);assertEquals(9030,service.firstCueMs());
            service.findAlternatives();assertEquals(2,service.variants().size());
            assertTrue(service.variants().stream().noneMatch(v->v.id().equals("9924227")));
            service.selectVariant("13534143",settings);assertEquals(1120,service.firstCueMs());
            int count=http.requests.size();service.update(track,settings);assertEquals(count,http.requests.size());
            service.retry();service.update(track,settings);
            assertEquals("/api/get/13534143",http.requests.getLast().uri().getPath());
            assertEquals(1120,service.firstCueMs());
        }
    }

    @Test void trackAdjustmentCanFixNineSecondsWithoutMovingOtherTracksSourcesOrRecords() {
        FakeHttp http=new FakeHttp(request-> request.uri().getHost().equals("lrclib.net")
                ?new Reply(200,"{\"id\":10,\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:09]First\\n[00:12]Second\"}")
                :new Reply(200,request.uri().getPath().equals("/search")?kugouCandidates():kugouContent("[00:02]Other source")));
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        var track=new MediaSnapshot("Song","Artist",0,180_000,true,null,1);
        try(var service=new LyricsService(http)) {
            service.update(track,settings);service.alignFirstLineNow(settings,1000);
            assertEquals(8000,service.trackOffsetMs(settings));assertEquals(0,settings.lyricOffsetMs);
            assertEquals("First",service.currentLine(1000,settings));assertEquals(1,service.countdownSeconds(0,settings));
            assertEquals(.5,service.lineProgress(2500,settings));
            settings.lyricsSource="KUGOU";service.update(track,settings);assertEquals(0,service.trackOffsetMs(settings));
            assertEquals("",service.currentLine(1000,settings));
            settings.lyricsSource="LRCLIB";service.update(track,settings);assertEquals(8000,service.trackOffsetMs(settings));
            service.setTrackOffsetMs(settings,0);assertEquals(0,service.offsetMs(settings));
        }
    }

    @Test void preferredRecordIsRevalidatedAndAutomaticSelectionCanBeRestored() {
        FakeHttp http=new FakeHttp(request->new Reply(200,request.uri().getPath().equals("/api/get/12")
                ? "{\"id\":12,\"trackName\":\"Different edit\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:01]Wrong\"}"
                : "{\"id\":10,\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:02]Right\"}"));
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        settings.lyricAdjustments.preferRecord("song\u0000artist\u0000180","12");
        try(var service=new LyricsService(http)) {
            var track=new MediaSnapshot("Song","Artist",0,180_000,true,null,1);
            service.update(track,settings);assertEquals(2000,service.firstCueMs());assertEquals("10",service.recordId());
            assertEquals(2,http.requests.size());
            service.useAutomaticRecord(settings);service.update(track,settings);
            assertEquals("",service.preferredRecord(settings));assertEquals("/api/get",http.requests.getLast().uri().getPath());
        }
    }

    @Test void alternativesRequireKnownDurationAndCannotPublishAfterTrackChanges() {
        CompletableFuture<HttpResponse<Object>> delayed=new CompletableFuture<>();
        FakeHttp http=new FakeHttp(request->new Reply(200,"{\"id\":10,\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:02]Right\"}")) {
            @SuppressWarnings({"unchecked","rawtypes"})
            @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request,HttpResponse.BodyHandler<T> handler) {
                if(request.uri().getPath().equals("/api/search")) return (CompletableFuture)delayed;
                return super.sendAsync(request,handler);
            }
        };
        var settings=new ClientConfig.MusicSettings();settings.enabled=true;settings.lyricsSource="LRCLIB";
        try(var service=new LyricsService(http)) {
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
            service.findAlternatives();assertTrue(service.alternativesLoading());
            service.update(MediaSnapshot.empty(),settings);
            assertTrue(delayed.isCancelled());assertFalse(service.alternativesLoading());assertTrue(service.variants().isEmpty());
        }
        FakeHttp empty=new FakeHttp(request->new Reply(200,"[]"));
        try(var service=new LyricsService(empty)) {
            service.update(new MediaSnapshot("Song","Artist",0,0,true,null,1),settings);
            int count=empty.requests.size();service.findAlternatives();
            assertEquals(count,empty.requests.size());assertEquals(LyricsService.Issue.MISSING_METADATA,service.alternativesIssue());
        }
    }

    @Test void blankOnlyTimestampRecordsNeverBlockARealSourceOrRecord() {
        String blank="{\"id\":1,\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"syncedLyrics\":\"[00:00]\\n[00:01]   \"}";
        FakeHttp http=new FakeHttp(request->request.uri().getHost().equals("lrclib.net")
                ? new Reply(200,request.uri().getPath().equals("/api/get")?blank:"["+blank+"]")
                : new Reply(200,request.uri().getPath().equals("/search")?kugouCandidates():kugouContent("[00:02]Real fixture")));
        try(var service=new LyricsService(http)) {
            var settings=new ClientConfig.MusicSettings();settings.enabled=true;
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
            assertEquals(LyricsService.Status.READY,service.status());assertEquals("KuGou",service.source());
            assertEquals(2000,service.firstCueMs());
        }
        assertTrue(LyricsService.parseKugou(JsonParser.parseString(kugouContent("[00:00]"))).isEmpty());
        String real="{\"id\":2,\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":181,\"syncedLyrics\":\"[00:03]Real fixture\"}";
        var records=JsonParser.parseString("["+blank+","+real+"]");
        assertEquals(3000,LyricsService.selectSearchResult(records,"Song","Artist",180_000).getFirst().timestampMs());
    }


    @Test void neteaseFiltersOtherPerformersAndVersionsBeforeDownloadingLyrics() {
        String search = "{\"result\":{\"songs\":[{\"id\":12,\"name\":\"Song\",\"duration\":180000,\"artists\":[{\"name\":\"Wrong\"}]},{\"id\":13,\"name\":\"Song\",\"duration\":210000,\"artists\":[{\"name\":\"Artist\"}]},{\"id\":14,\"name\":\"Song\",\"duration\":180500,\"artists\":[{\"name\":\"Artist\"}]}]}}";
        FakeHttp http = new FakeHttp(r -> new Reply(200, r.method().equals("POST") ? search : "{\"lrc\":{\"lyric\":\"[00:00]First\\n[00:02]Second\"}}"));
        try (var service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true; settings.lyricsSource = "NETEASE";
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1), settings);
            assertEquals("NetEase",service.source()); assertTrue(service.hasSyncedLyrics());
            assertEquals("First",service.currentLine(0,settings)); assertEquals("Second",service.currentLine(2000,settings));
            assertEquals("POST",http.requests.getFirst().method());
            assertEquals(2,http.requests.size()); assertTrue(http.requests.getLast().uri().getQuery().contains("id=14&"));
        }
    }
    @Test void lyricsOvhPlainTextIsReadableButNeverPretendsToHaveTimedCues() {
        FakeHttp http = new FakeHttp(r -> new Reply(200,"{\"lyrics\":\"Первая строка\\nВторая строка\"}"));
        try (var service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true; settings.lyricsSource = "LYRICS_OVH";
            service.update(new MediaSnapshot("Song title","Artist name",0,180_000,true,null,1),settings);
            assertEquals(LyricsService.Status.READY,service.status()); assertEquals("lyrics.ovh",service.source());
            assertFalse(service.hasSyncedLyrics()); assertEquals(2,service.displayLines().size());
            assertTrue(service.displayLines().stream().allMatch(line->line.timestampMs()==-1));
            assertTrue(service.lines(settings).isEmpty()); assertEquals("",service.currentLine(50000,settings));
            service.alignFirstLineNow(settings,50000); assertEquals(0,service.trackOffsetMs(settings));
            assertTrue(http.requests.getFirst().uri().getRawPath().contains("Artist%20name/Song%20title"));
        }
    }
    @Test void autoUsesPlainFallbackOnlyAfterTimedProvidersHaveNoMatch() {
        FakeHttp http = new FakeHttp(r -> r.uri().getHost().equals("api.lyrics.ovh")
                ? new Reply(200,"{\"lyrics\":\"First plain line\\nSecond plain line\"}") : new Reply(200,"{}"));
        try (var service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true;
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
            assertEquals("lyrics.ovh",service.source()); assertEquals(2,service.displayLines().size());
            assertFalse(service.hasSyncedLyrics()); assertEquals(LyricsService.Status.READY,service.status());
            assertEquals("api.lyrics.ovh",http.requests.getLast().uri().getHost());
        }
    }
    @Test void syncedKugouBeatsPlainLrclibInAutoMode() {
        FakeHttp http = new FakeHttp(r -> r.uri().getHost().equals("lrclib.net")
                ? new Reply(200,r.uri().getPath().equals("/api/get") ? "{\"trackName\":\"Song\",\"artistName\":\"Artist\",\"duration\":180,\"plainLyrics\":\"Plain text\"}" : "[]")
                : new Reply(200,r.uri().getPath().equals("/search") ? kugouCandidates() : kugouContent("[00:00]Timed text")));
        try (var service = new LyricsService(http)) {
            var settings = new ClientConfig.MusicSettings(); settings.enabled = true;
            service.update(new MediaSnapshot("Song","Artist",0,180_000,true,null,1),settings);
            assertEquals("KuGou",service.source()); assertTrue(service.hasSyncedLyrics());
            assertEquals("Timed text",service.currentLine(0,settings));
        }
    }
    @Test void plainTextIsBoundedAndRemovesFormattingControlsWithoutInventingTime() {
        var lines=LyricsService.plainLines("§cHello\n\n"+"x".repeat(800)+"\n"+"Line\n".repeat(9000));
        assertEquals(8192,lines.size()); assertEquals("Hello",lines.getFirst().text());
        assertEquals(512,lines.get(1).text().length()); assertEquals(-1,lines.getLast().timestampMs());
        assertTrue(LyricsService.plainLines("x".repeat(1_048_577)).isEmpty());
    }

    private record Reply(int status, String json) {}

    /** Deterministic in-memory transport; no network, executors or Minecraft instance. */
    private static class FakeHttp extends HttpClient {
        private final Function<HttpRequest, Reply> responder;
        private final List<HttpRequest> requests = new ArrayList<>();
        FakeHttp(Function<HttpRequest, Reply> responder) { this.responder = responder; }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
            requests.add(request);
            Reply reply = responder.apply(request);
            HttpHeaders headers = HttpHeaders.of(Map.of(), (key, value) -> true);
            HttpResponse.BodySubscriber<T> subscriber = handler.apply(new HttpResponse.ResponseInfo() {
                @Override public int statusCode() { return reply.status(); }
                @Override public HttpHeaders headers() { return headers; }
                @Override public Version version() { return Version.HTTP_1_1; }
            });
            subscriber.onSubscribe(new Flow.Subscription() {
                @Override public void request(long count) {}
                @Override public void cancel() {}
            });
            subscriber.onNext(List.of(ByteBuffer.wrap(reply.json().getBytes(StandardCharsets.UTF_8))));
            subscriber.onComplete();
            return subscriber.getBody().toCompletableFuture().thenApply(body -> new HttpResponse<>() {
                @Override public int statusCode() { return reply.status(); }
                @Override public HttpRequest request() { return request; }
                @Override public Optional<HttpResponse<T>> previousResponse() { return Optional.empty(); }
                @Override public HttpHeaders headers() { return headers; }
                @Override public T body() { return body; }
                @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
                @Override public URI uri() { return request.uri(); }
                @Override public Version version() { return Version.HTTP_1_1; }
            });
        }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler,
                HttpResponse.PushPromiseHandler<T> pushHandler) { return sendAsync(request, handler); }
        @Override public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) { return sendAsync(request, handler).join(); }
        @Override public Optional<CookieHandler> cookieHandler() { return Optional.empty(); }
        @Override public Optional<Duration> connectTimeout() { return Optional.empty(); }
        @Override public Redirect followRedirects() { return Redirect.NEVER; }
        @Override public Optional<ProxySelector> proxy() { return Optional.empty(); }
        @Override public SSLContext sslContext() { throw new UnsupportedOperationException(); }
        @Override public SSLParameters sslParameters() { return new SSLParameters(); }
        @Override public Optional<Authenticator> authenticator() { return Optional.empty(); }
        @Override public Version version() { return Version.HTTP_1_1; }
        @Override public Optional<Executor> executor() { return Optional.empty(); }
        @Override public void shutdownNow() {}
    }
}
