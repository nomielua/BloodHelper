package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PendingMediaPlaybackTest {
    private static MediaSnapshot sample(boolean playing, long now, String token) {
        return new MediaSnapshot("Song", "Artist", 5000, 90000, playing, null, 1, true, token, 0, false, 1, now);
    }
    @Test void pauseAndResumeUpdateBeforeNextNativeObservation() {
        var pending = new PendingMediaPlayback(); String token = "a".repeat(32);
        var sample = sample(true, 1_000_000_000L, token);
        pending.toggle(sample, 1_100_000_000L);
        assertFalse(pending.view(sample, 1_200_000_000L).playing());
        assertEquals(5100, pending.view(sample, 1_200_000_000L).positionMs());
        pending.toggle(sample, 1_250_000_000L);
        assertTrue(pending.view(sample, 1_300_000_000L).playing());
        assertEquals(5150, pending.view(sample, 1_300_000_000L).positionMs());
    }
    @Test void confirmedRejectedAndChangedTracksReconcile() {
        var pending = new PendingMediaPlayback(); String token = "a".repeat(32);
        var sample = sample(true, 1_000_000_000L, token);
        pending.toggle(sample, 1_100_000_000L);
        var confirmed = sample(false, 1_200_000_000L, token);
        assertSame(confirmed, pending.view(confirmed, 1_300_000_000L));
        pending.toggle(sample, 1_400_000_000L);
        assertSame(sample, pending.view(sample, 3_000_000_000L));
        pending.toggle(sample, 3_100_000_000L);
        var changed = sample(true, 3_200_000_000L, "b".repeat(32));
        assertSame(changed, pending.view(changed, 3_300_000_000L));
    }
}
