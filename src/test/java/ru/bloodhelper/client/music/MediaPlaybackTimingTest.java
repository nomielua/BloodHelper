package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaPlaybackTimingTest {
    private static final long EPOCH = 1_700_000_000_000L;
    private static final long RECEIVED = 10_000_000_000L;

    @Test void slowPipeAndDelayedFirstRenderDoNotResetThePlaybackClock() {
        MediaSnapshot sample = new MediaProtocol().accept(packet(true, 1000, 1, EPOCH - 180), EPOCH, RECEIVED);
        assertEquals(1180, sample.positionMs());
        assertEquals(1280, sample.playbackPosition(RECEIVED + 100_000_000));
        // Opening the island later must not set a new observation anchor or repeat a lyric.
        assertEquals(1780, sample.playbackPosition(RECEIVED + 600_000_000));
    }

    @Test void pauseSeekAndPlaybackRateAreAuthoritativeAtEveryObservation() {
        MediaProtocol protocol = new MediaProtocol();
        MediaSnapshot fast = protocol.accept(packet(true, 10_000, 1.5, EPOCH - 100), EPOCH, RECEIVED);
        assertEquals(10_900, fast.playbackPosition(RECEIVED + 500_000_000));
        MediaSnapshot paused = protocol.accept(packet(false, 10_400, 1.5, EPOCH - 500), EPOCH, RECEIVED);
        assertEquals(10_400, paused.playbackPosition(RECEIVED + 5_000_000_000L));
        MediaSnapshot seekBack = protocol.accept(packet(true, 2000, 1, EPOCH), EPOCH, RECEIVED);
        assertEquals(2100, seekBack.playbackPosition(RECEIVED + 100_000_000));
    }

    @Test void badWallClockAndStaleConnectionCannotRunLyricsIndefinitely() {
        MediaSnapshot future = new MediaProtocol().accept(packet(true, 1000, 1, EPOCH + 50_000), EPOCH, RECEIVED);
        assertEquals(1000, future.positionMs());
        assertEquals(2500, future.playbackPosition(RECEIVED + 60_000_000_000L));
        assertEquals(1000, future.playbackPosition(RECEIVED - 1_000_000_000));
        MediaSnapshot stale = new MediaProtocol().accept(packet(true, 1000, 1, EPOCH - 60_000), EPOCH, RECEIVED);
        assertEquals(2500, stale.positionMs());
        MediaSnapshot end = new MediaProtocol().accept(packet(true, 59_900, 1, EPOCH), EPOCH, RECEIVED);
        assertEquals(60_000, end.playbackPosition(RECEIVED + 1_000_000_000));
    }

    @Test void legacyPacketsUseReceiptClockAndNonFiniteOrNegativeRatesStayBounded() {
        MediaProtocol protocol = new MediaProtocol();
        String legacy = "{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Song\",\"playing\":true,\"positionMs\":1000}";
        assertEquals(1500, protocol.accept(legacy, EPOCH, RECEIVED).playbackPosition(RECEIVED + 500_000_000));
        assertEquals(1000, protocol.accept(packet(true, 1000, -1, EPOCH), EPOCH, RECEIVED)
                .playbackPosition(RECEIVED + 500_000_000));
        assertEquals(16, protocol.accept(packet(true, 1000, 500, EPOCH), EPOCH, RECEIVED).playbackRate());
    }

    private static String packet(boolean playing, long position, double rate, long epoch) {
        return "{\"kind\":\"snapshot\",\"available\":true,\"title\":\"Song\",\"playing\":" + playing
                + ",\"positionMs\":" + position + ",\"durationMs\":60000,\"playbackRate\":" + rate
                + ",\"observedAtEpochMs\":" + epoch + "}";
    }
}
