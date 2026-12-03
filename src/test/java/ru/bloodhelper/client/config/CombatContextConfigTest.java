package ru.bloodhelper.client.config;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CombatContextConfigTest {
    @TempDir Path directory;

    @Test void endNoticeDefaultsOnInsideDisabledPvpModuleAndPersists() throws Exception {
        ConfigStore.init(directory);
        var config = ConfigStore.get();
        assertFalse(config.pvp.enabled);
        assertTrue(config.pvp.endNotification);
        config.pvp.enabled = true;
        config.pvp.endNotification = false;
        ConfigStore.saveProfile("PvP");
        config.pvp.endNotification = true;
        assertTrue(ConfigStore.loadProfile("PvP"));
        assertTrue(ConfigStore.get().pvp.enabled);
        assertFalse(ConfigStore.get().pvp.endNotification);
    }

    @Test void independentCombatLayoutAndSixtyPercentReductionSurviveProfileRoundTrip() throws Exception {
        ConfigStore.init(directory);
        var config = ConfigStore.get();
        config.armor.enabled = true;
        config.armor.position.x = .11;
        config.armor.position.scale = .7;
        config.combatHud.enabled = true;
        config.combatHud.compactMusic = false;
        var combat = config.combatHud.ensure("armor", config.armor.position, "LEFT", false);
        combat.position.x = .69;
        combat.position.scale = .9;
        config.musicDucking.enabled = true;
        assertEquals(60, config.musicDucking.reductionPercent);
        ConfigStore.saveProfile("Combat");
        config.armor.position.x = .4;
        config.combatHud.layout.clear();
        config.combatHud.enabled = false;
        config.musicDucking.enabled = false;
        config.musicDucking.reductionPercent = 10;
        assertTrue(ConfigStore.loadProfile("Combat"));
        var loaded = ConfigStore.get();
        assertTrue(loaded.combatHud.enabled);
        assertFalse(loaded.combatHud.compactMusic);
        assertTrue(loaded.musicDucking.enabled);
        assertEquals(60, loaded.musicDucking.reductionPercent);
        assertTrue(loaded.armor.enabled);
        assertFalse(loaded.music.enabled);
        assertFalse(loaded.pvp.enabled);
        assertEquals(.11, loaded.armor.position.x);
        assertEquals(.7, loaded.armor.position.scale);
        var savedPose = loaded.combatHud.layout.get("armor").position;
        assertEquals(.69, savedPose.x);
        assertEquals(.9, savedPose.scale);
        savedPose.x = .2;
        assertEquals(.11, loaded.armor.position.x);
    }
}
