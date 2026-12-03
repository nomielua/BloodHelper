package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.bloodhelper.client.modules.WaypointMath;
import static org.junit.jupiter.api.Assertions.*;

class QolDefaultsConfigTest {
    @TempDir Path temporary;

    @Test void listedModulesStartDisabledWithAnEmptyQuickWheelAndNotebook() {
        var config = new ClientConfig(); config.sanitize();
        boolean[] values=enabled(config);
        assertTrue(values[13]); // Existing resource-pack preload default.
        for(int i=0;i<values.length;i++) if(i!=13) assertFalse(values[i]);
        assertFalse(config.slotLocks.enabled);
        assertFalse(config.combatTimeline.enabled);
        assertFalse(config.combatHud.enabled); assertFalse(config.musicDucking.enabled);
        assertFalse(config.dropGuard.enabled);
        assertEquals(4, config.quickCommands.slots.length);
        for (var slot : config.quickCommands.slots) assertTrue(slot.label.isEmpty() && slot.value.isEmpty());
        assertTrue(config.abilityGuide.entries.isEmpty()); assertTrue(config.waypoints.entries.isEmpty());
        assertFalse(config.streamer.hidesChat()); assertFalse(config.streamer.hidesCoordinates());
    }

    @Test void missingLegacySectionsRemainOffWithoutResettingExistingPreferences() throws Exception {
        Path directory = temporary.resolve("bloodhelper"); Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), """
                {"schemaVersion":4,"language":"en","music":{"enabled":true},"effects":{"enabled":true}}
                """);
        ConfigStore.init(temporary); var config = ConfigStore.get();
        assertTrue(config.music.enabled); assertTrue(config.effects.enabled); assertEquals("en", config.language);
        assertNewModulesOff(config);
        ConfigStore.save(); ConfigStore.init(temporary); assertNewModulesOff(ConfigStore.get());
        assertTrue(ConfigStore.get().music.enabled); assertTrue(ConfigStore.get().effects.enabled);
    }

    @Test void explicitNullLegacySectionsBecomeSafeDisabledDefaults() throws Exception {
        Path directory = temporary.resolve("bloodhelper"); Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), """
                {"schemaVersion":4,"armor":{"enabled":true},"abilityGuide":null,"quickCommands":null,"waypoints":null,"streamer":null,"zoom":null,"deathScreenshot":null,"chatMentions":null,"cooldownReady":null,"combatTimeline":null,"combatHud":null,"musicDucking":null,"dropGuard":null}
                """);
        ConfigStore.init(temporary); assertTrue(ConfigStore.get().armor.enabled); assertNewModulesOff(ConfigStore.get());
        assertNotNull(ConfigStore.get().abilityGuide.entries); assertNotNull(ConfigStore.get().waypoints.entries);
        assertEquals(4, ConfigStore.get().quickCommands.slots.length);
    }

    @Test void allSixModuleSettingsAndDataSurviveAProfileRoundTrip() throws Exception {
        ConfigStore.init(temporary); var config = ConfigStore.get();
        config.abilityGuide.enabled = config.quickCommands.enabled = config.waypoints.enabled = config.streamer.enabled = true;
        var guide = new AbilityGuideSettings.Entry(); guide.id = "a".repeat(64); guide.name = "Лудо-меч";
        guide.itemId = "minecraft:diamond_sword"; guide.description = new ArrayList<>(List.of("Серверное описание"));
        guide.notes = "Своя заметка"; config.abilityGuide.entries.add(guide);
        config.quickCommands.slots[0] = new QuickCommandsSettings.Slot("GG", "GG");
        config.quickCommands.slots[1] = new QuickCommandsSettings.Slot("Spawn", "/spawn");
        config.waypoints.maxVisible = 6; config.waypoints.showCoordinates = true; config.waypoints.position.scale = 1.2;
        var marker = new WaypointSettings.Entry(); marker.scope = WaypointMath.remoteScope("example.test:25566");
        marker.name = "База"; marker.x = 123; marker.y = 65; marker.z = -987; marker.color = 0xFF34AA88;
        config.waypoints.entries.add(marker);
        config.streamer.hideChat = false; config.streamer.hideNickname = false;
        config.zoom.enabled = true; config.zoom.toggle = true; config.zoom.magnification = 7.5; config.zoom.sensitivity = .2;
        config.zoom.scrollEnabled = false; config.zoom.relativeSensitivity = false; config.zoom.rememberZoom = true;
        config.zoom.scrollStep = 1.25; config.zoom.zoomInSeconds = .4; config.zoom.zoomOutSeconds = .3;
        config.deathScreenshot.enabled = true; config.deathScreenshot.notifySaved = false; config.deathScreenshot.galleryLimit = 40;
        ConfigStore.saveProfile("QOL");
        config.abilityGuide.entries.clear(); config.quickCommands.slots[0].value = "changed";
        config.waypoints.entries.clear(); config.streamer.hideChat = true;
        config.abilityGuide.enabled = config.quickCommands.enabled = config.waypoints.enabled = config.streamer.enabled = false;
        config.zoom.enabled = false; config.zoom.toggle = false; config.zoom.magnification = 2; config.zoom.sensitivity = 1;
        config.zoom.scrollEnabled = true; config.zoom.relativeSensitivity = true; config.zoom.rememberZoom = false;
        config.zoom.scrollStep = 2; config.zoom.zoomInSeconds = 0; config.zoom.zoomOutSeconds = 0;
        config.deathScreenshot.enabled = false; config.deathScreenshot.notifySaved = true; config.deathScreenshot.galleryLimit = 10;
        assertTrue(ConfigStore.loadProfile("QOL")); var restored = ConfigStore.get();
        assertTrue(restored.abilityGuide.enabled); assertTrue(restored.quickCommands.enabled);
        assertTrue(restored.waypoints.enabled); assertTrue(restored.streamer.enabled);
        assertTrue(restored.zoom.enabled); assertTrue(restored.zoom.toggle);
        assertEquals(7.5, restored.zoom.magnification); assertEquals(.2, restored.zoom.sensitivity);
        assertFalse(restored.zoom.scrollEnabled); assertFalse(restored.zoom.relativeSensitivity); assertTrue(restored.zoom.rememberZoom);
        assertEquals(1.25, restored.zoom.scrollStep); assertEquals(.4, restored.zoom.zoomInSeconds); assertEquals(.3, restored.zoom.zoomOutSeconds);
        assertTrue(restored.deathScreenshot.enabled); assertFalse(restored.deathScreenshot.notifySaved);
        assertEquals(40, restored.deathScreenshot.galleryLimit);
        assertEquals("Своя заметка", restored.abilityGuide.entries.getFirst().notes);
        assertEquals(List.of("Серверное описание"), restored.abilityGuide.entries.getFirst().description);
        assertEquals("GG", restored.quickCommands.slots[0].value); assertEquals("/spawn", restored.quickCommands.slots[1].value);
        assertEquals(6, restored.waypoints.maxVisible); assertTrue(restored.waypoints.showCoordinates);
        assertEquals(1.2, restored.waypoints.position.scale); assertEquals(marker.scope, restored.waypoints.entries.getFirst().scope);
        assertEquals(0xFF34AA88, restored.waypoints.entries.getFirst().color); assertEquals(-987, restored.waypoints.entries.getFirst().z);
        assertFalse(restored.streamer.hideChat); assertFalse(restored.streamer.hideNickname); assertTrue(restored.streamer.hideCoordinates);
        ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().streamer.enabled); assertEquals("GG", ConfigStore.get().quickCommands.slots[0].value);
        assertEquals("Своя заметка", ConfigStore.get().abilityGuide.entries.getFirst().notes);
    }

    private static void assertNewModulesOff(ClientConfig config) {
        assertFalse(config.abilityGuide.enabled); assertFalse(config.quickCommands.enabled);
        assertFalse(config.waypoints.enabled); assertFalse(config.streamer.enabled);
        assertFalse(config.zoom.enabled); assertFalse(config.deathScreenshot.enabled);
        assertFalse(config.chatMentions.enabled); assertFalse(config.cooldownReady.enabled); assertFalse(config.combatTimeline.enabled);
        assertFalse(config.combatHud.enabled); assertFalse(config.musicDucking.enabled);
        assertFalse(config.dropGuard.enabled);
    }
    private static boolean[] enabled(ClientConfig c) {
        return new boolean[]{c.cooldowns.enabled,c.pvp.enabled,c.music.enabled,c.armor.enabled,c.itemCounter.enabled,
                c.notifications.enabled,c.performance.enabled,c.session.enabled,c.effects.enabled,c.deathRecap.enabled,
                c.chatTools.enabled,c.opponentCooldowns.enabled,c.legendarySounds.enabled,c.resourcePack.enabled,
                c.abilityGuide.enabled,c.quickCommands.enabled,c.waypoints.enabled,c.streamer.enabled,c.zoom.enabled,c.deathScreenshot.enabled,c.chatMentions.enabled,c.cooldownReady.enabled,c.combatHud.enabled,c.musicDucking.enabled,c.dropGuard.enabled};
    }
}
