package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ChatShulkerConfigTest {
    @TempDir Path temporary;

    @Test void defaultsAndOldProfilesLeaveNewModulesOff() throws Exception {
        assertDisabled(new ClientConfig());
        Path folder = temporary.resolve("bloodhelper");
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("client.json"), """
                {"schemaVersion":4,"music":{"enabled":true},"chatTools":{"enabled":true},
                 "shulkerPreview":null,"chatDrafts":null,"coordinateLinks":null,"backgroundAlerts":null}
                """);
        ConfigStore.init(temporary);
        assertDisabled(ConfigStore.get());
        assertTrue(ConfigStore.get().music.enabled);
        assertTrue(ConfigStore.get().chatTools.enabled);
    }

    @Test void independentOptionsSurviveDiskAndProfileChanges() throws Exception {
        ConfigStore.init(temporary);
        var c = ConfigStore.get();
        c.shulkerPreview.enabled = true;
        c.shulkerPreview.scale = 1.6;
        c.chatDrafts.enabled = true;
        c.coordinateLinks.enabled = true;
        c.backgroundAlerts.enabled = true;
        c.backgroundAlerts.mentions = false;
        c.backgroundAlerts.combat = true;
        c.backgroundAlerts.disconnect = false;
        c.backgroundAlerts.sound = true;
        c.backgroundAlerts.cooldownSeconds = 27;
        ConfigStore.saveProfile("Chat and containers");
        ConfigStore.save();
        ConfigStore.init(temporary);
        assertConfigured(ConfigStore.get());
        ConfigStore.get().chatDrafts.enabled = false;
        ConfigStore.get().shulkerPreview.scale = .5;
        assertTrue(ConfigStore.loadProfile("Chat and containers"));
        assertConfigured(ConfigStore.get());
        String json = Files.readString(temporary.resolve("bloodhelper/client.json"));
        assertFalse(json.contains("draftText"), "Chat contents must not become a config field");
    }

    @Test void malformedSizesAndIntervalsAreBounded() {
        var c = new ClientConfig();
        c.shulkerPreview.scale = Double.NaN;
        c.backgroundAlerts.cooldownSeconds = Integer.MIN_VALUE;
        c.sanitize();
        assertEquals(1, c.shulkerPreview.scale);
        assertEquals(3, c.backgroundAlerts.cooldownSeconds);
        c.shulkerPreview.scale = 200;
        c.backgroundAlerts.cooldownSeconds = 1000;
        c.sanitize();
        assertEquals(2, c.shulkerPreview.scale);
        assertEquals(60, c.backgroundAlerts.cooldownSeconds);
    }

    private static void assertDisabled(ClientConfig c) {
        c.sanitize();
        assertFalse(c.shulkerPreview.enabled);
        assertFalse(c.chatDrafts.enabled);
        assertFalse(c.coordinateLinks.enabled);
        assertFalse(c.backgroundAlerts.enabled);
    }

    private static void assertConfigured(ClientConfig c) {
        assertTrue(c.shulkerPreview.enabled);
        assertEquals(1.6, c.shulkerPreview.scale);
        assertTrue(c.chatDrafts.enabled);
        assertTrue(c.coordinateLinks.enabled);
        assertTrue(c.backgroundAlerts.enabled);
        assertFalse(c.backgroundAlerts.mentions);
        assertTrue(c.backgroundAlerts.combat);
        assertFalse(c.backgroundAlerts.disconnect);
        assertTrue(c.backgroundAlerts.sound);
        assertEquals(27, c.backgroundAlerts.cooldownSeconds);
    }
}
