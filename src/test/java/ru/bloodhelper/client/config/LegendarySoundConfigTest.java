package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LegendarySoundConfigTest {
    @TempDir Path temporary;

    @Test void olderProfilesAddDisabledAudioWithoutChangingExistingModules() throws Exception {
        Path directory = temporary.resolve("bloodhelper"); Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), "{\"music\":{\"enabled\":true},\"guiScale\":1.25,\"schemaVersion\":4}");
        ConfigStore.init(temporary);
        var c = ConfigStore.get();
        assertFalse(c.legendarySounds.enabled); assertEquals(1, c.legendarySounds.volume);
        assertEquals(1, c.legendarySounds.abilityVolume("unknown"));
        assertTrue(c.music.enabled); assertEquals(1.25, c.guiScale);
    }

    @Test void volumeSettingsSurviveDiskAndProfileRoundTrips() throws Exception {
        ConfigStore.init(temporary);
        var s = ConfigStore.get().legendarySounds;
        s.enabled = true; s.volume = .55; s.minecraftVolume = .8;
        s.abilities.put("gamble.jackpot_start", .15); s.abilities.put("railgun.shot", 0d);
        s.killEffectsMode = "SELECTED"; s.killEffectsVolume = .4; s.killEffects.put("portal", .2);
        ConfigStore.save(); ConfigStore.init(temporary);
        assertChoices();
        ConfigStore.saveProfile("Quiet legends");
        ConfigStore.get().legendarySounds = new ClientConfig.LegendarySoundSettings();
        assertTrue(ConfigStore.loadProfile("Quiet legends")); assertChoices();
    }

    @Test void malformedSettingsCannotAmplifyOrProduceNonFiniteGains() {
        var c = new ClientConfig(); var s = c.legendarySounds;
        s.volume = Double.NaN; s.abilities = new LinkedHashMap<>();
        s.abilities.put("loud", 9d); s.abilities.put("negative", -2d);
        s.abilities.put("nan", Double.NaN); s.abilities.put("infinite", Double.POSITIVE_INFINITY);
        s.abilities.put("null", null); s.abilities.put("../bad", .2); s.abilities.put(null, .3);
        c.sanitize();
        assertEquals(1, s.volume); assertEquals(1, s.abilityVolume("loud"));
        assertEquals(0, s.abilityVolume("negative")); assertEquals(1, s.abilityVolume("nan"));
        assertEquals(1, s.abilityVolume("infinite")); assertEquals(1, s.abilityVolume("null"));
        assertEquals(5, s.abilities.size());
        s.volume = 10; c.sanitize(); assertEquals(1, s.volume);
        s.volume = -1; c.sanitize(); assertEquals(0, s.volume);
        c.legendarySounds = null; c.sanitize(); assertFalse(c.legendarySounds.enabled);
    }

    private void assertChoices() {
        var s = ConfigStore.get().legendarySounds;
        assertTrue(s.enabled); assertEquals(.55, s.volume); assertEquals(.8, s.minecraftVolume);
        assertEquals(.15, s.abilityVolume("gamble.jackpot_start"));
        assertEquals(0, s.abilityVolume("railgun.shot"));
        assertEquals("SELECTED", s.killEffectsMode); assertEquals(.4, s.killEffectsVolume); assertEquals(.2, s.killEffectVolume("portal"));
    }
}
