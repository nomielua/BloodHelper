package ru.bloodhelper.client.config;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.bloodhelper.client.hud.FeatureAlerts;
import static org.junit.jupiter.api.Assertions.*;

class CombatToolsConfigTest {
    @TempDir Path directory;

    @Test void alertsRequireTheirOwnerButNotTheNotificationsWatchers() {
        var c = new ClientConfig(); c.sanitize();
        assertFalse(FeatureAlerts.enabled(c));
        c.chatMentions.enabled = true;
        assertTrue(FeatureAlerts.ownerEnabled("chatMentions", c));
        assertFalse(c.notifications.enabled);
        c.streamer.enabled = true;
        assertFalse(FeatureAlerts.displayAllowed("feature:chatMentions:mention", c));
        c.cooldownReady.enabled = true;
        assertTrue(FeatureAlerts.displayAllowed("feature:cooldownReady:minecraft:ender_pearl", c));
        c.cooldownReady.notify = false;
        assertFalse(FeatureAlerts.enabled(c));
        c.streamer.enabled = false; c.chatMentions.notification = false;
        assertFalse(FeatureAlerts.enabled(c));
        assertFalse(FeatureAlerts.ownerEnabled("unknown", c));
    }

    @Test void profilesRoundTripSettingsAndSelectedGroupsWithoutEnablingUnrelatedModules() throws Exception {
        ConfigStore.init(directory); var c = ConfigStore.get();
        c.chatMentions.enabled = true; c.chatMentions.highlight = false;
        c.chatMentions.soundVolume = .09; c.chatMentions.cooldownSeconds = 8;
        c.cooldownReady.enabled = true; c.cooldownReady.onlySelected = true;
        c.cooldownReady.minimumSeconds = 4; c.cooldownReady.selectedGroups.add("bloodstone:light_mace");
        c.combatTimeline.enabled = true; c.combatTimeline.windowSeconds = 35; c.combatTimeline.showEffects = false;
        ConfigStore.saveProfile("Combat");
        c.chatMentions.enabled = false; c.chatMentions.soundVolume = .2; c.chatMentions.highlight = true;
        c.cooldownReady.enabled = false; c.cooldownReady.selectedGroups.clear();
        c.combatTimeline.enabled = false; c.combatTimeline.windowSeconds = 10; c.combatTimeline.showEffects = true;
        assertTrue(ConfigStore.loadProfile("Combat")); c = ConfigStore.get();
        assertTrue(c.chatMentions.enabled); assertFalse(c.chatMentions.highlight);
        assertEquals(.09,c.chatMentions.soundVolume); assertEquals(8,c.chatMentions.cooldownSeconds);
        assertTrue(c.cooldownReady.enabled); assertTrue(c.cooldownReady.onlySelected);
        assertEquals(4,c.cooldownReady.minimumSeconds); assertEquals(List.of("bloodstone:light_mace"),c.cooldownReady.selectedGroups);
        assertTrue(c.combatTimeline.enabled); assertEquals(35,c.combatTimeline.windowSeconds); assertFalse(c.combatTimeline.showEffects);
        assertFalse(c.notifications.enabled); assertFalse(c.deathRecap.enabled); assertFalse(c.music.enabled);
    }
}
