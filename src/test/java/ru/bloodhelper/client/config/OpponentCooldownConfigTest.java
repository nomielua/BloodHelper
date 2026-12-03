package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OpponentCooldownConfigTest {
    @TempDir Path temporary;

    @Test void oldConfigurationAddsDisabledWorldLabelsAndKeepsExistingChoices() throws Exception {
        Path dir = temporary.resolve("bloodhelper");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("client.json"), """
                {"schemaVersion":4,"music":{"enabled":true},"hudAboveChat":false,
                 "armor":{"enabled":true,"position":{"x":0.4,"y":0.7,"scale":1.25}}}
                """);
        ConfigStore.init(temporary);
        ClientConfig c = ConfigStore.get();
        var p = c.opponentCooldowns;
        assertFalse(p.enabled);
        assertEquals(1, p.scale);
        assertEquals(32, p.maxDistance);
        assertEquals(4, p.maxVisible);
        assertTrue(p.background);
        assertTrue(p.abilityIcons);
        assertTrue(c.music.enabled);
        assertTrue(c.armor.enabled);
        assertFalse(c.hudAboveChat);
        assertEquals(.4, c.armor.position.x);
        assertEquals(.7, c.armor.position.y);
        assertEquals(1.25, c.armor.position.scale);
    }

    @Test void worldLabelSettingsSurviveSavingLoadingAndProfileSwitches() throws Exception {
        ConfigStore.init(temporary);
        var p = ConfigStore.get().opponentCooldowns;
        p.enabled = true;
        p.scale = 1.45;
        p.maxDistance = 48;
        p.maxVisible = 7;
        p.background = false;
        p.abilityIcons = false;
        ConfigStore.save();
        ConfigStore.init(temporary);
        assertSavedChoices(ConfigStore.get().opponentCooldowns);
        ConfigStore.saveProfile("World labels");
        ConfigStore.get().opponentCooldowns = new ClientConfig.OpponentCooldownSettings();
        assertTrue(ConfigStore.loadProfile("World labels"));
        assertSavedChoices(ConfigStore.get().opponentCooldowns);
    }

    @Test void malformedRenderValuesAreBoundedAndNonFiniteValuesUseDefaults() {
        ClientConfig c = new ClientConfig();
        var p = c.opponentCooldowns;
        p.enabled = true;
        p.scale = -1;
        p.maxDistance = 500;
        p.maxVisible = 0;
        c.sanitize();
        assertEquals(.5, p.scale);
        assertEquals(64, p.maxDistance);
        assertEquals(1, p.maxVisible);
        assertTrue(p.enabled);

        p.scale = 100;
        p.maxDistance = -1;
        p.maxVisible = Integer.MAX_VALUE;
        c.sanitize();
        assertEquals(2, p.scale);
        assertEquals(8, p.maxDistance);
        assertEquals(8, p.maxVisible);

        p.scale = Double.NaN;
        p.maxDistance = Double.POSITIVE_INFINITY;
        c.sanitize();
        assertEquals(1, p.scale);
        assertEquals(32, p.maxDistance);
    }

    private static void assertSavedChoices(ClientConfig.OpponentCooldownSettings p) {
        assertTrue(p.enabled);
        assertEquals(1.45, p.scale);
        assertEquals(48, p.maxDistance);
        assertEquals(7, p.maxVisible);
        assertFalse(p.background);
        assertFalse(p.abilityIcons);
    }
}
