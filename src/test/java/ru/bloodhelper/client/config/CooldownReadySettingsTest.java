package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CooldownReadySettingsTest {
    @Test void DefaultOffAllActualGroupsExceptPvpAreEligible() {
        var config = new CooldownReadySettings();
        assertFalse(config.enabled); assertTrue(config.notify); assertTrue(config.sound);
        assertTrue(config.accepts("minecraft:ender_pearl", "bloodstone:pvp"));
        assertFalse(config.accepts("bloodstone:pvp", "bloodstone:pvp"));
    }
    @Test void OnlySelectedRetainsAnIdIndependentOfTheHeldOrOwnedItem() {
        var config = new CooldownReadySettings(); config.onlySelected = true;
        config.selectedGroups.add("bloodstone:ludo"); config.sanitize();
        assertTrue(config.accepts("bloodstone:ludo", "bloodstone:pvp"));
        assertFalse(config.accepts("minecraft:ender_pearl", "bloodstone:pvp"));
        assertFalse(config.accepts("bloodstone:pvp", "bloodstone:pvp"));
    }
    @Test void SanitizeBoundsAndRemovesInvalidDuplicateOrNullValues() {
        var config = new CooldownReadySettings(); config.minimumSeconds = -1;
        config.selectedGroups = new ArrayList<>(Arrays.asList(null, "minecraft:ender_pearl", "../bad", "UPPERCASE:item", "minecraft:ender_pearl"));
        config.sanitize(); assertEquals(0, config.minimumSeconds);
        assertEquals(java.util.List.of("minecraft:ender_pearl"), config.selectedGroups);
        config.volume = Double.NaN; config.sanitize(); assertEquals(.18, config.volume);
        config.volume = 2; config.sanitize(); assertEquals(1, config.volume);
        config.minimumSeconds = Integer.MAX_VALUE;
        for (int i = 0; i < 1000; i++) config.selectedGroups.add("server:group" + i);
        config.sanitize(); assertEquals(60, config.minimumSeconds);
        assertEquals(CooldownReadySettings.MAX_GROUPS, config.selectedGroups.size());
        config.selectedGroups = null; config.sanitize(); assertTrue(config.selectedGroups.isEmpty());
    }
}
