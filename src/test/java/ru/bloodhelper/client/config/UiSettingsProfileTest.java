package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UiSettingsProfileTest {
    @TempDir Path directory;

    @Test void legacyAndNullSectionsKeepEnabledModulesAndPositions() throws Exception {
        var folder = Files.createDirectories(directory.resolve("bloodhelper"));
        Files.writeString(folder.resolve("client.json"), """
            {"schemaVersion":4,"themeMode":null,"hudEditor":null,"renderQuality":null,
             "music":{"enabled":true,"position":{"x":0.31,"y":0.42,"scale":0.8}}}
            """);
        ConfigStore.init(directory);
        var c = ConfigStore.get();
        assertEquals("DARK", c.themeMode);
        assertEquals("BALANCED", c.renderQuality.glassQuality);
        assertFalse(c.renderQuality.diagnostics);
        assertTrue(c.hudEditor.snapping);
        assertFalse(c.hudEditor.chatEditingEnabled);
        assertTrue(c.hudEditor.showChatEditor);
        assertTrue(c.hudEditor.normalLocks.isEmpty());
        assertTrue(c.music.enabled);
        assertEquals(.31, c.music.position.x);
        assertEquals(.8, c.music.position.scale);
        assertFalse(c.combatHud.enabled);
    }

    @Test void restartAndProfilesPreserveThemeQualityAndSeparateLocks() throws Exception {
        ConfigStore.init(directory);
        var c = ConfigStore.get();
        c.themeMode = "LIGHT"; c.renderQuality.glassQuality = "LOW";
        c.renderQuality.shadows = false; c.renderQuality.animationSpeed = 1.5;
        c.hudEditor.snapping = false; c.hudEditor.gap = 12;
        c.hudEditor.chatEditingEnabled = true;
        c.hudEditor.showChatEditor = false;
        c.hudEditor.normalLocks.add("armor"); c.hudEditor.combatLocks.add("effects");
        ConfigStore.saveProfile("Editor");
        c.themeMode = "DARK"; c.hudEditor.normalLocks.clear(); c.hudEditor.showChatEditor = true;
        assertTrue(ConfigStore.loadProfile("Editor"));
        ConfigStore.init(directory);
        c = ConfigStore.get();
        assertEquals("LIGHT", c.themeMode);
        assertEquals("LOW", c.renderQuality.glassQuality);
        assertFalse(c.renderQuality.shadows);
        assertEquals(1.5, c.renderQuality.animationSpeed);
        assertFalse(c.hudEditor.snapping);
        assertTrue(c.hudEditor.chatEditingEnabled);
        assertFalse(c.hudEditor.showChatEditor);
        assertEquals(12, c.hudEditor.gap);
        assertEquals(Set.of("armor"), c.hudEditor.normalLocks);
        assertEquals(Set.of("effects"), c.hudEditor.combatLocks);
        assertFalse(c.music.enabled);
    }
}
