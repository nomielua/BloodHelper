package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class MediaBridgePlatformTest {
    @Test void linuxIsSupportedWithoutChangingWindowsOrMacDetection() {
        assertEquals(MediaBridgePlatform.WINDOWS, MediaBridgePlatform.fromName("Windows 11"));
        assertEquals(MediaBridgePlatform.LINUX, MediaBridgePlatform.fromName("Linux"));
        assertEquals(MediaBridgePlatform.UNSUPPORTED, MediaBridgePlatform.fromName("Mac OS X"));
        assertEquals(MediaBridgePlatform.UNSUPPORTED, MediaBridgePlatform.fromName("Darwin"));
        try (var service = new MediaService(MediaBridgePlatform.LINUX)) {
            assertTrue(service.isSupported());
            assertFalse(service.isEnabled());
            assertEquals("stopped", service.status());
            // Constructing a service does not launch discovery or control a player.
            assertFalse(service.snapshot().available());
            assertFalse(service.setVolume(.2));
        }
    }
    @Test void linuxInvocationUsesIsolatedPythonAndOneEncodedSourceArgument() throws Exception {
        if (MediaBridgePlatform.current() != MediaBridgePlatform.LINUX) return;
        String source = "org.mpris.MediaPlayer2.player;$(touch bad)";
        var args = MediaBridgePlatform.LINUX.arguments(Path.of("/tmp/path with spaces"), source);
        assertEquals(5, args.size());
        assertEquals("-I", args.get(1));
        assertEquals("-u", args.get(2));
        assertEquals("/tmp/path with spaces/media-linux.py", args.get(3));
        assertEquals(source, new String(Base64.getDecoder().decode(args.get(4)), StandardCharsets.UTF_8));
    }
    @Test void sessionBusDiagnosticDoesNotInventMediaAndCanBeCleared() {
        var protocol = new MediaProtocol();
        protocol.accept("{\"kind\":\"diagnostic\",\"message\":\"session_bus_unavailable\"}");
        assertEquals("session_bus_unavailable", protocol.diagnostic());
        assertFalse(protocol.current().available());
        protocol.accept("{\"kind\":\"snapshot\",\"available\":false}");
        assertEquals("session_bus_unavailable", protocol.diagnostic());
        protocol.accept("{\"kind\":\"diagnostic\",\"message\":\"\"}");
        assertEquals("", protocol.diagnostic());
    }
    @Test void mprisCatalogueRetainsStableServiceIdAndHumanReadableLabel() {
        assertEquals("Spotify", MediaSources.labelFor("org.mpris.MediaPlayer2.spotify"));
        assertEquals("VLC", MediaSources.labelFor("org.mpris.MediaPlayer2.vlc.instance12"));
        assertEquals("Audacious", MediaSources.labelFor("org.mpris.MediaPlayer2.Audacious"));
        String id = "org.mpris.MediaPlayer2.chromium.instance123";
        var protocol = new MediaProtocol();
        protocol.accept("{\"kind\":\"sources\",\"apps\":[{\"id\":\"" + id + "\",\"playing\":true}],\"activeId\":\"" + id + "\"}");
        assertEquals(id, protocol.sources().activeId());
        assertTrue(protocol.sources().apps().getFirst().playing());
    }
}
