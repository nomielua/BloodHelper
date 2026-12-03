package ru.bloodhelper.client.config;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DropGuardProfileTest {
    @TempDir Path directory;

    @Test void profileAndRestartPreserveProtectionWithoutEnablingOtherModules() throws Exception {
        ConfigStore.init(directory);
        var settings = ConfigStore.get();
        settings.dropGuard.enabled = true;
        settings.dropGuard.protectedItems.add(new DropGuardSettings.Entry(
                "minecraft:mace", "Лайт-мейс", "Лайт-мейс", "bloodstone:light_mace", "a".repeat(64)));
        ConfigStore.saveProfile("Protected");
        settings.dropGuard.enabled = false;
        settings.dropGuard.protectedItems.clear();
        assertTrue(ConfigStore.loadProfile("Protected"));
        ConfigStore.init(directory);
        var restored = ConfigStore.get();
        assertTrue(restored.dropGuard.enabled);
        assertEquals(1, restored.dropGuard.protectedItems.size());
        var item = restored.dropGuard.protectedItems.getFirst();
        assertEquals("minecraft:mace", item.itemId);
        assertEquals("Лайт-мейс", item.customName);
        assertEquals("bloodstone:light_mace", item.itemModel);
        assertEquals("a".repeat(64), item.customModel);
        assertFalse(restored.music.enabled);
        assertFalse(restored.combatHud.enabled);
        assertFalse(restored.musicDucking.enabled);
    }
}
