package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PendingMediaSeekTest {
    private static final String TRACK = "0123456789abcdef0123456789abcdef";
    private static final String OTHER = "fedcba9876543210fedcba9876543210";
    private static final long START = 10_000_000_000L;

    private static MediaSnapshot sample(String track, long position, long request, boolean accepted,
                                        boolean playing, long now) {
        return new MediaSnapshot("Title", "Artist", position, 180_000, playing, null, 1,
                true, track, request, accepted, 1, now);
    }

    @Test void acceptedAckWithOldTimelineDoesNotLoseRepeatedForwardOrBackwardPresses() {
        for (long delta : new long[]{10_000, -10_000}) {
            PendingMediaSeek pending = new PendingMediaSeek();
            MediaSnapshot initial = sample(TRACK, 40_000, 0, false, false, START);
            MediaSeekCommand first = MediaSeekCommand.create(initial, TRACK, 1, pending.base(initial, START) + delta);
            assertNotNull(first);
            pending.queued(first, START);

            long later = START + 100_000_000;
            MediaSnapshot acceptedButStale = sample(TRACK, 40_000, 1, true, false, later);
            MediaSeekCommand second = MediaSeekCommand.create(acceptedButStale, TRACK, 2,
                    pending.base(acceptedButStale, later) + delta);
            assertNotNull(second);
            assertEquals(40_000 + 2 * delta, second.positionMs());
            pending.queued(second, later);

            // An older ACK is still not confirmation of the newest target.
            assertEquals(second.positionMs(), pending.base(acceptedButStale, later + 50_000_000));
        }
    }

    @Test void matchingNativePositionReleasesPendingBaseAndPlaybackContinues() {
        PendingMediaSeek pending = new PendingMediaSeek();
        pending.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        long later = START + 400_000_000;
        MediaSnapshot arrived = sample(TRACK, 50_300, 1, true, true, later);
        assertEquals(50_300, pending.base(arrived, later));
        assertEquals(50_550, pending.base(arrived, later + 250_000_000));
    }

    @Test void acknowledgedNativePositionCanIncludePlaybackSinceTheRequest() {
        PendingMediaSeek pending = new PendingMediaSeek();
        pending.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        long later = START + 1_800_000_000;
        MediaSnapshot arrived = sample(TRACK, 51_800, 1, true, true, later);
        assertEquals(51_800, pending.base(arrived, later));
    }

    @Test void extrapolatingAnOldSampleDoesNotConfirmTheSeek() {
        PendingMediaSeek pending = new PendingMediaSeek();
        pending.queued(new MediaSeekCommand(TRACK, 1, 42_000), START);
        MediaSnapshot stale = sample(TRACK, 40_000, 1, true, true, START);
        assertEquals(42_000, pending.base(stale, START + 1_000_000_000));
    }

    @Test void rejectionTrackChangeAndTimeoutReturnToTheObservedTimeline() {
        long later = START + 100_000_000;
        PendingMediaSeek rejected = new PendingMediaSeek();
        rejected.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        assertEquals(40_000, rejected.base(sample(TRACK, 40_000, 1, false, false, later), later));
        // A late contradictory ACK cannot resurrect a rejected target.
        assertEquals(41_000, rejected.base(sample(TRACK, 41_000, 1, true, false, later), later));

        PendingMediaSeek changed = new PendingMediaSeek();
        changed.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        assertEquals(2000, changed.base(sample(OTHER, 2000, 0, false, false, later), later));

        PendingMediaSeek expired = new PendingMediaSeek();
        expired.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        long timeout = START + 2_000_000_000;
        assertEquals(40_000, expired.base(sample(TRACK, 40_000, 1, true, false, timeout), timeout));
    }

    @Test void disabledSessionClearsThePendingTarget() {
        PendingMediaSeek pending = new PendingMediaSeek();
        pending.queued(new MediaSeekCommand(TRACK, 1, 50_000), START);
        assertEquals(0, pending.base(MediaSnapshot.empty(), START));
        assertEquals(40_000, pending.base(sample(TRACK, 40_000, 0, false, false, START), START));
    }
}
