package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaFavoriteTest {
    static final String TRACK = "0123456789abcdef0123456789abcdef";
    static final String OTHER = "fedcba9876543210fedcba9876543210";
    static final long NOW = 10_000_000_000L;

    static MediaSnapshot sample(String token, String extra) {
        return new MediaProtocol().accept("{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Title\",\"artist\":\"Artist\","
                + "\"trackToken\":\"" + token + "\",\"favoriteProvider\":\"spotify\",\"canFavorite\":true,\"favoriteStatus\":\"ready\"" + extra + "}");
    }

    @Test void typedRequestIsBoundToTheDisplayedTrack() {
        var track = sample(TRACK, "");
        assertEquals("favorite:" + TRACK + ":4", MediaFavoriteCommand.create(track, TRACK, 4).encode());
        assertNull(MediaFavoriteCommand.create(track, OTHER, 4));
        assertNull(MediaFavoriteCommand.create(track, TRACK, 0));
        assertNull(MediaFavoriteCommand.create(track, TRACK, -2));
        assertNull(MediaFavoriteCommand.create(sample("bad:next", ""), "bad:next", 4));
        assertNull(MediaFavoriteCommand.create(MediaSnapshot.empty(), "", 4));
    }

    @Test void alreadySavedOrUnobservablePlayerCannotBeToggledOff() {
        assertNull(MediaFavoriteCommand.create(sample(TRACK, ",\"favorite\":true,\"favoriteStatus\":\"saved\""), TRACK, 1));
        assertNull(MediaFavoriteCommand.create(sample(TRACK, ",\"canFavorite\":false"), TRACK, 1));
        assertNull(MediaFavoriteCommand.create(sample(TRACK, ",\"favoriteProvider\":\"unknown\""), TRACK, 1));
        assertNull(MediaFavoriteCommand.create(sample(TRACK, ",\"favoriteStatus\":\"pending\""), TRACK, 1));
    }

    @Test void successfulStateRequiresObservedFavoriteAndCompletedRequest() {
        assertFalse(sample(TRACK, ",\"favoriteAccepted\":true,\"favoriteRequestId\":8").favorite().accepted());
        assertFalse(sample(TRACK, ",\"favoriteAccepted\":true,\"favorite\":true").favorite().accepted());
        var saved = sample(TRACK, ",\"favoriteAccepted\":true,\"favorite\":true,\"favoriteRequestId\":8");
        assertTrue(saved.favorite().accepted());
        assertTrue(saved.favorite().saved());
        assertEquals(saved.favorite(), saved.withVolume(.4).favorite());
        assertFalse(sample("", ",\"favorite\":true").favorite().saved());
    }

    @Test void olderPacketsAndMalformedAcksCannotEnableFavorite() {
        var protocol = new MediaProtocol();
        assertFalse(protocol.accept("{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Old player\"}").favorite().available());
        for (String id : new String[]{"-1", "1.5", "999999999999999999999999"})
            assertEquals(0, sample(TRACK, ",\"favoriteRequestId\":" + id).favorite().requestId());
        assertEquals("unavailable", sample(TRACK, ",\"favoriteStatus\":\"invented\"").favorite().status());
        assertFalse(sample(TRACK, ",\"favoriteStatus\":\"invented\"").favorite().canAdd());
    }

    @Test void doubleClicksStayPendingUntilMatchingCompletionWithoutOptimisticLike() {
        var track = sample(TRACK, "");
        var pending = new PendingMediaFavorite();
        pending.queued(MediaFavoriteCommand.create(track, TRACK, 7), NOW);
        assertTrue(pending.active(track, NOW + 100_000_000));
        assertFalse(track.favorite().saved());
        assertTrue(pending.active(sample(TRACK, ",\"favoriteRequestId\":6"), NOW + 200_000_000));
        assertFalse(pending.active(sample(TRACK, ",\"favoriteRequestId\":7,\"favoriteStatus\":\"not_confirmed\""), NOW + 300_000_000));
    }

    @Test void locallyDiscardedRequestsReleasePendingButCannotClearANewerClick() {
        var track = sample(TRACK, "");
        var pending = new PendingMediaFavorite();
        pending.queued(MediaFavoriteCommand.create(track, TRACK, 8), NOW);
        pending.rejected("favorite:" + TRACK + ":7");
        assertTrue(pending.active(track, NOW));
        pending.rejected("favorite:" + TRACK + ":8");
        assertFalse(pending.active(track, NOW));
    }

    @Test void trackSwitchDisconnectAndTimeoutReleasePendingRequest() {
        for (var next : new MediaSnapshot[]{sample(OTHER, ""), MediaSnapshot.empty(), sample(TRACK, ",\"favorite\":true")}) {
            var pending = new PendingMediaFavorite();
            pending.queued(MediaFavoriteCommand.create(sample(TRACK, ""), TRACK, 1), NOW);
            assertFalse(pending.active(next, NOW + 100_000_000));
        }
        var pending = new PendingMediaFavorite();
        var track = sample(TRACK, "");
        pending.queued(MediaFavoriteCommand.create(track, TRACK, 1), NOW);
        assertTrue(pending.active(track, NOW + 9_999_000_000L));
        assertFalse(pending.active(track, NOW + 10_000_000_000L));
    }
}
