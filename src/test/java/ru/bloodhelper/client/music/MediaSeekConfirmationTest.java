package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaSeekConfirmationTest {
    private static final String TRACK = "0123456789abcdef0123456789abcdef";
    private static final long NOW = 10_000_000_000L;

    private static MediaSnapshot sample(long position, long requestId, boolean accepted, boolean playing, double rate) {
        return new MediaSnapshot("Title", "Artist", position, 180_000, playing, null, 1,
                true, TRACK, requestId, accepted, rate, NOW);
    }

    @Test void zeroSeekCanBeConfirmedAfterPlaybackHasAlreadyAdvanced() {
        var arrived = sample(1800, 7, true, true, 1);
        assertTrue(MediaSeekConfirmation.arrived(arrived, 7, 0, 1_800_000_000L));
        assertTrue(MediaSeekConfirmation.arrived(sample(1, 7, true, false, 1), 7, 0, 100_000_000L));
    }

    @Test void unrelatedOrRejectedAcknowledgementsCannotConfirmTheNewestRequest() {
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 6, true, true, 1), 7, 0, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 8, true, true, 1), 7, 0, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 7, false, true, 1), 7, 0, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(40_000, 7, true, true, 1), 7, 0, 1_800_000_000L));
    }

    @Test void extrapolatingAnOldObservationCannotConfirmASeek() {
        var stale = sample(40_000, 7, true, true, 1);
        assertEquals(41_000, stale.playbackPosition(NOW + 1_000_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(stale, 7, 42_000, 1_000_000_000L));
    }

    @Test void elapsedAllowanceFollowsPlaybackRateAndStopsWhenPaused() {
        assertTrue(MediaSeekConfirmation.arrived(sample(3600, 7, true, true, 2), 7, 0, 1_800_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(3600, 7, true, true, .5), 7, 0, 1_800_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(1800, 7, true, false, 2), 7, 0, 1_800_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(1800, 7, true, true, 0), 7, 0, 1_800_000_000L));
    }

    @Test void unavailableOrInvalidRequestsCannotConfirm() {
        assertFalse(MediaSeekConfirmation.arrived(MediaSnapshot.empty(), 7, 0, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 7, true, true, 1), 0, 0, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 7, true, true, 1), 7, -1, 100_000_000L));
        assertFalse(MediaSeekConfirmation.arrived(sample(0, 7, true, true, 1), 7, 0, -1));
    }
}
