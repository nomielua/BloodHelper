package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BloodstonePackConfigTest {
    @TempDir Path temporary;

    @Test void olderProfilesUseTheEstablishedPackPreloadDefault() throws Exception {
        Path directory = temporary.resolve("bloodhelper");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"),
                "{\"schemaVersion\":4,\"language\":\"en\",\"music\":{\"enabled\":true}}");
        ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().resourcePack.enabled);
        assertTrue(ConfigStore.get().music.enabled);
        assertEquals("en", ConfigStore.get().language);
    }

    @Test void explicitDownloadChoiceSurvivesDiskAndProfiles() throws Exception {
        ConfigStore.init(temporary);
        ConfigStore.get().resourcePack.enabled = true;
        ConfigStore.save();
        ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().resourcePack.enabled);
        ConfigStore.saveProfile("Bloodstone pack");
        ConfigStore.get().resourcePack.enabled = false;
        assertTrue(ConfigStore.loadProfile("Bloodstone pack"));
        assertTrue(ConfigStore.get().resourcePack.enabled);
        assertFalse(ConfigStore.get().music.enabled);
    }

    @Test void nullPackSettingsRestoreEstablishedPreloadDefault() {
        ClientConfig config = new ClientConfig();
        config.resourcePack = null;
        config.legendarySounds.enabled = true;
        config.sanitize();
        assertTrue(config.resourcePack.enabled);
        assertTrue(config.legendarySounds.enabled);
    }
}
