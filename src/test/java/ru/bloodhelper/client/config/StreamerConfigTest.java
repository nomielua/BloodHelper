package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StreamerConfigTest {
    @TempDir Path temporary;

    @Test void disabledModeLeavesEverySurfaceUnmodified() {
        StreamerSettings settings = new StreamerSettings();
        assertFalse(settings.enabled);
        assertFalse(settings.hidesChat());
        assertFalse(settings.hidesCoordinates());
        assertFalse(settings.hidesServerAddress());
        assertFalse(settings.hidesNickname());
        assertFalse(settings.hidesServerOverlays());
        assertFalse(settings.hidesNametags());
        assertFalse(settings.hidesDebug());
        assertEquals("OriginalPlayer", settings.displayName("OriginalPlayer"));
    }

    @Test void togglingIsImmediateAndNeverRewritesIdentity() {
        StreamerSettings settings = new StreamerSettings();
        String original = "OriginalPlayer";
        settings.enabled = true;
        assertTrue(settings.hidesChat());
        assertTrue(settings.hidesCoordinates());
        assertTrue(settings.hidesServerAddress());
        assertTrue(settings.hidesNickname());
        assertTrue(settings.hidesServerOverlays());
        assertTrue(settings.hidesNametags());
        assertTrue(settings.hidesDebug());
        assertEquals("Streamer", settings.displayName(original));
        settings.enabled = false;
        assertEquals("OriginalPlayer", settings.displayName(original));
        assertEquals("OriginalPlayer", original);
    }

    @Test void choicesAreIndependentAndSensitiveDebugRemainsHidden() {
        StreamerSettings settings = new StreamerSettings();
        settings.enabled = true;
        settings.hideChat = false;
        settings.hideServerOverlays = false;
        settings.hideNametags = false;
        settings.hideCoordinates = false;
        settings.hideNickname = false;
        assertFalse(settings.hidesChat());
        assertFalse(settings.hidesServerOverlays());
        assertFalse(settings.hidesNametags());
        assertFalse(settings.hidesCoordinates());
        assertTrue(settings.hidesDebug(), "F3 also exposes server information");
        settings.hideServerAddress = false;
        assertFalse(settings.hidesDebug());
        settings.hideNickname = true;
        assertTrue(settings.hidesDebug(), "F3 may contain player/account information");
    }

    @Test void oldAndNullProfilesStayDisabled() throws Exception {
        Path directory = temporary.resolve("bloodhelper");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), "{\"schemaVersion\":4,\"streamer\":null}");
        ConfigStore.init(temporary);
        assertNotNull(ConfigStore.get().streamer);
        assertFalse(ConfigStore.get().streamer.enabled);
    }

    @Test void choicesRoundTripThroughDiskAndProfiles() throws Exception {
        ConfigStore.init(temporary);
        var settings = ConfigStore.get().streamer;
        settings.enabled = true;
        settings.hideChat = false;
        settings.hideServerOverlays = false;
        ConfigStore.save();
        ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().streamer.enabled);
        assertFalse(ConfigStore.get().streamer.hideChat);
        ConfigStore.saveProfile("Stream");
        ConfigStore.get().streamer.enabled = false;
        ConfigStore.get().streamer.hideChat = true;
        assertTrue(ConfigStore.loadProfile("Stream"));
        assertTrue(ConfigStore.get().streamer.enabled);
        assertFalse(ConfigStore.get().streamer.hideChat);
        assertFalse(ConfigStore.get().streamer.hideServerOverlays);
        assertTrue(ConfigStore.get().streamer.hideCoordinates);
        assertTrue(ConfigStore.get().streamer.hideServerAddress);
    }
    @Test void ownerDisablingFeaturesCannotExposeLocallyHiddenIdentity() throws Exception {
        ConfigStore.init(temporary);
        var saved=ConfigStore.get(); saved.streamer.enabled=true;
        var runtime=new ClientConfig();
        ru.bloodhelper.client.policy.RuntimeConfig.refresh(runtime,saved,null,false,null,java.util.Map.of(),id -> !id.equals("streamer"),false);
        assertFalse(runtime.streamer.enabled, "the remote module restriction remains effective");
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideNickname());
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideNametags());
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideCoordinates());
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideServerAddress());
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideChat());
        assertTrue(ru.bloodhelper.client.modules.StreamerMode.hideDebug());
        assertEquals("Streamer",ru.bloodhelper.client.modules.StreamerMode.displayName("OriginalPlayer"));
        ru.bloodhelper.client.policy.RuntimeConfig.refresh(runtime,saved,null,false,null,java.util.Map.of(),id -> true,true);
        assertFalse(runtime.streamer.enabled);
        assertEquals("Streamer",ru.bloodhelper.client.modules.StreamerMode.displayName("OriginalPlayer"));
        saved.streamer.enabled=false;
        assertFalse(ru.bloodhelper.client.modules.StreamerMode.hideNickname());
        assertEquals("OriginalPlayer",ru.bloodhelper.client.modules.StreamerMode.displayName("OriginalPlayer"));
    }
}
