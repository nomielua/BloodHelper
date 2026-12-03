package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaSeekCommandTest {
    private static final String TRACK = "0123456789abcdef0123456789abcdef";
    private static final String OTHER = "fedcba9876543210fedcba9876543210";

    private static MediaSnapshot track(boolean supported, long duration, String token) {
        return new MediaSnapshot("Title", "Artist", 50, duration, true, null, 1, supported, token, 0, false);
    }

    @Test void clampsGesturesToTrackAndUsesOnlyTypedWireFields() {
        assertEquals(0, MediaSeekCommand.create(track(true, 2000, TRACK), TRACK, 1, Long.MIN_VALUE).positionMs());
        assertEquals(2000, MediaSeekCommand.create(track(true, 2000, TRACK), TRACK, 2, Long.MAX_VALUE).positionMs());
        assertEquals("seek:" + TRACK + ":3:1234",
                MediaSeekCommand.create(track(true, 2000, TRACK), TRACK, 3, 1234).encode());
    }

    @Test void limitsHugeDurationsBeforeWindowsTickConversion() {
        assertEquals(31_536_000_000L,
                MediaSeekCommand.create(track(true, Long.MAX_VALUE, TRACK), TRACK, 1, Long.MAX_VALUE).positionMs());
    }

    @Test void unsupportedUnknownDurationMalformedTokenAndStaleTrackCannotSeek() {
        assertNull(MediaSeekCommand.create(track(false, 2000, TRACK), TRACK, 1, 1000));
        assertNull(MediaSeekCommand.create(track(true, 0, TRACK), TRACK, 1, 1000));
        assertNull(MediaSeekCommand.create(track(true, 2000, "bad\nnext"), "bad\nnext", 1, 1000));
        assertNull(MediaSeekCommand.create(track(true, 2000, TRACK), OTHER, 1, 1000));
        assertNull(MediaSeekCommand.create(track(true, 2000, TRACK), TRACK, 0, 1000));
        assertNull(MediaSeekCommand.create(MediaSnapshot.empty(), "", 1, 1000));
    }

    @Test void protocolKeepsCapabilitiesAndAcknowledgementSeparateFromArtworkRevision() {
        MediaProtocol protocol = new MediaProtocol();
        MediaSnapshot first = protocol.accept(packet(TRACK, ",\"canSeek\":true"));
        MediaSnapshot accepted = protocol.accept(packet(TRACK, ",\"canSeek\":true,\"seekRequestId\":12,\"seekAccepted\":true"));
        assertTrue(first.canSeek());
        assertEquals(12, accepted.seekRequestId());
        assertTrue(accepted.seekAccepted());
        assertEquals(first.revision(), accepted.revision());
        MediaSnapshot rejected = protocol.accept(packet(TRACK, ",\"canSeek\":false,\"seekRequestId\":13,\"seekAccepted\":false"));
        assertFalse(rejected.canSeek());
        assertFalse(rejected.seekAccepted());
        assertEquals(13, rejected.seekRequestId());
    }

    @Test void sameTitleInNewSessionGetsNewIdentityAndDropsOldArtwork() {
        MediaProtocol protocol = new MediaProtocol();
        MediaSnapshot first = protocol.accept(packet(TRACK, ",\"canSeek\":true,\"artworkBase64\":\"AQID\""));
        MediaSnapshot second = protocol.accept(packet(OTHER, ",\"canSeek\":true"));
        assertTrue(second.revision() > first.revision());
        assertNull(second.artwork());
        assertNull(MediaSeekCommand.create(second, TRACK, 20, 1000));
        assertFalse(protocol.clear().canSeek());
        assertEquals("", protocol.current().trackToken());
    }

    @Test void oldPacketsAndMalformedIdsCannotPretendToAcknowledgeASeek() {
        MediaProtocol protocol = new MediaProtocol();
        assertFalse(protocol.accept(packet("", "")).canSeek());
        for (String value : new String[]{"-1", "1.5", "9999999999999999999999999"}) {
            assertEquals(0, protocol.accept(packet(TRACK, ",\"canSeek\":true,\"seekRequestId\":" + value)).seekRequestId());
        }
    }

    private static String packet(String token, String extra) {
        return "{\"kind\":\"snapshot\",\"available\":true,\"playing\":true,\"title\":\"Title\",\"artist\":\"Artist\","
                + "\"positionMs\":50,\"durationMs\":2000,\"trackToken\":\"" + token + "\"" + extra + "}";
    }
}
