package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaVolumeTest {
    private static final String TOKEN = "0123456789abcdef0123456789abcdef";
    private static final String OTHER = "fedcba9876543210fedcba9876543210";
    private static final long NOW = 20_000_000_000L;

    private static MediaSnapshot sample(boolean enabled, double level, String token, long request, boolean accepted) {
        return new MediaSnapshot("Song", "Artist", 4000, 180000, true, null, 1,
                true, TOKEN, 9, true, 1, NOW, enabled, level, token, request, accepted);
    }

    @Test void wireCommandClampsAndNeverContainsPlayerSuppliedStrings() {
        MediaSnapshot sample = sample(true, .4, TOKEN, 0, false);
        assertEquals("volume:" + TOKEN + ":1:1000", MediaVolumeCommand.create(sample, TOKEN, 1, 50).encode());
        assertEquals("volume:" + TOKEN + ":2:0", MediaVolumeCommand.create(sample, TOKEN, 2, -50).encode());
        assertEquals(.457, MediaVolumeCommand.create(sample, TOKEN, 3, .4567).volume());
        assertNull(MediaVolumeCommand.create(sample, OTHER, 1, .5));
        assertNull(MediaVolumeCommand.create(sample, TOKEN, 0, .5));
        assertNull(MediaVolumeCommand.create(sample, TOKEN, 1, Double.NaN));
        assertNull(MediaVolumeCommand.create(sample, TOKEN, 1, Double.POSITIVE_INFINITY));
        assertNull(MediaVolumeCommand.create(sample(false, .4, TOKEN, 0, false), TOKEN, 1, .5));
        assertNull(MediaVolumeCommand.create(MediaSnapshot.empty(), "", 1, .5));
    }

    @Test void missingCapabilityBadTokenAndNonFiniteLevelAreNeverInteractive() {
        assertFalse(sample(true, .5, "bad\nnext", 0, false).canControlVolume());
        assertFalse(sample(true, Double.NaN, TOKEN, 0, false).canControlVolume());
        assertFalse(sample(false, .5, TOKEN, 0, false).canControlVolume());
        assertFalse(new MediaSnapshot("Song", "Artist", 0, 1000, true, null, 1).canControlVolume());
        assertEquals(1, sample(true, 2, TOKEN, 0, false).volume());
        assertEquals(0, sample(true, -1, TOKEN, 0, false).volume());
    }

    @Test void pendingLatestDragSurvivesOlderAcksThenUsesConfirmedNativeVolume() {
        PendingMediaVolume pending = new PendingMediaVolume();
        pending.queued(new MediaVolumeCommand(TOKEN, 5, 800), NOW);
        MediaSnapshot oldAck = sample(true, .3, TOKEN, 4, true);
        MediaSnapshot optimistic = pending.reconcile(oldAck, NOW + 50_000_000);
        assertEquals(.8, optimistic.volume());
        assertEquals(oldAck.positionMs(), optimistic.positionMs());
        assertEquals(oldAck.observedAtNanos(), optimistic.observedAtNanos());
        assertEquals(9, optimistic.seekRequestId());
        MediaSnapshot success = sample(true, .799, TOKEN, 5, true);
        assertSame(success, pending.reconcile(success, NOW + 100_000_000));
        MediaSnapshot laterExternalChange = sample(true, .4, TOKEN, 5, true);
        assertSame(laterExternalChange, pending.reconcile(laterExternalChange, NOW + 150_000_000));
    }

    @Test void rejectionTimeoutNewTargetAndDisableClearPendingIntent() {
        for (MediaSnapshot observation : new MediaSnapshot[] {
                sample(true, .3, TOKEN, 5, false), sample(true, .2, OTHER, 0, false), MediaSnapshot.empty()}) {
            PendingMediaVolume pending = new PendingMediaVolume();
            pending.queued(new MediaVolumeCommand(TOKEN, 5, 800), NOW);
            assertSame(observation, pending.reconcile(observation, NOW + 100_000_000));
        }
        PendingMediaVolume expired = new PendingMediaVolume();
        expired.queued(new MediaVolumeCommand(TOKEN, 5, 800), NOW);
        MediaSnapshot noAck = sample(true, .3, TOKEN, 4, true);
        assertSame(noAck, expired.reconcile(noAck, NOW + 2_000_000_000));
        expired.queued(new MediaVolumeCommand(TOKEN, 6, 700), NOW);
        expired.clear();
        assertSame(noAck, expired.reconcile(noAck, NOW));
    }

    @Test void volumeProtocolDoesNotInvalidateArtworkOrChangeSeekAcknowledgement() {
        MediaProtocol protocol = new MediaProtocol();
        MediaSnapshot first = protocol.accept(packet(",\"volume\":0.4,\"canControlVolume\":true,\"artworkBase64\":\"AQID\""));
        MediaSnapshot changed = protocol.accept(packet(",\"volume\":0.8,\"canControlVolume\":true,\"volumeRequestId\":12,\"volumeAccepted\":true"));
        assertTrue(changed.canControlVolume());
        assertEquals(.8, changed.volume());
        assertEquals(12, changed.volumeRequestId());
        assertTrue(changed.volumeAccepted());
        assertEquals(first.revision(), changed.revision());
        assertArrayEquals(first.artwork(), changed.artwork());
        assertEquals(9, changed.seekRequestId());
        assertFalse(protocol.accept(packet(",\"canControlVolume\":true")).canControlVolume());
        assertEquals(0, protocol.accept(packet(",\"volumeRequestId\":1.2,\"volumeAccepted\":true")).volumeRequestId());
        assertFalse(protocol.clear().canControlVolume());
    }

    private static String packet(String extra) {
        return "{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Song\",\"artist\":\"Artist\","
                + "\"trackToken\":\"" + TOKEN + "\",\"volumeTargetToken\":\"" + TOKEN
                + "\",\"seekRequestId\":9,\"seekAccepted\":true" + extra + "}";
    }
}
