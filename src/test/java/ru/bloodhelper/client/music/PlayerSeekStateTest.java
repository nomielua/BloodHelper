package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerSeekStateTest {
    private static final String TRACK = "0123456789abcdef0123456789abcdef";
    private static final long NOW = 10_000_000_000L;
    private static MediaSnapshot sample(String track, long position, long ack, boolean accepted, long now) {
        return new MediaSnapshot("Song", "Artist", position, 120_000, true, null, 1,
                true, track, ack, accepted, 1, now);
    }
    @Test void exactZeroRetainedUntilDelayedNativeAcknowledgementThenTimeAdvances() {
        var seek = new PlayerSeekState();
        assertTrue(seek.begin(sample(TRACK, 40000, 0, false, NOW), 0)); assertEquals(0, seek.target());
        seek.submitted(7, NOW);
        assertEquals(0, seek.observe(sample(TRACK, 41000, 6, true, NOW + 1_000_000_000L), NOW + 1_000_000_000L));
        assertEquals(300, seek.observe(sample(TRACK, 300, 7, true, NOW + 1_800_000_000L), NOW + 1_800_000_000L));
        assertEquals(1300, seek.observe(sample(TRACK, 1300, 7, true, NOW + 2_800_000_000L), NOW + 2_800_000_000L));
    }
    @Test void TrackChangesCancelDraggingAndCannotSeekTheReplacementSong() {
        var seek = new PlayerSeekState(); seek.begin(sample(TRACK, 40000, 0, false, NOW), .7);
        seek.observe(sample("abcdefabcdefabcdefabcdefabcdefab", 1000, 0, false, NOW), NOW);
        assertFalse(seek.dragging()); assertEquals("", seek.token());
        assertFalse(seek.begin(MediaSnapshot.empty(), .5));
    }
    @Test void rejectedTimedOutAndUnqueuedRequestsReturnToObservedPosition() {
        for (int variant = 0; variant < 3; variant++) {
            var seek = new PlayerSeekState(); seek.begin(sample(TRACK, 40000, 0, false, NOW), 0);
            seek.submitted(variant == 0 ? 0 : 7, NOW);
            long then = NOW + (variant == 2 ? 2_100_000_000L : 100_000_000L);
            assertEquals(42000, seek.observe(sample(TRACK, 42000, 7, false, then), then));
            assertFalse(seek.dragging());
        }
    }
    @Test void dragClampsBothEndsAndCancelNeverLeavesPendingTarget() {
        var seek = new PlayerSeekState(); seek.begin(sample(TRACK, 40000, 0, false, NOW), -10);
        assertEquals(0, seek.target()); seek.move(10); assertEquals(120000, seek.target());
        seek.move(Double.NaN); assertEquals(0, seek.target()); seek.cancel();
        assertEquals(40000, seek.observe(sample(TRACK, 40000, 0, false, NOW), NOW));
    }
}
