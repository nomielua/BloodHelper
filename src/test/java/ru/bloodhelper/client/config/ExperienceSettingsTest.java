package ru.bloodhelper.client.config;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class ExperienceSettingsTest {
    @TempDir Path directory;
    @Test void oldSettingsKeepUserPositionsAndNewFeaturesStayOptIn()throws Exception {
        Files.createDirectories(directory.resolve("bloodhelper"));Files.writeString(directory.resolve("bloodhelper/client.json"),"""
            {"cooldowns":{"enabled":true,"position":{"x":0.73,"y":0.22,"scale":1.4}},"hudMenuEffects":false}
            """);
        ConfigStore.init(directory);var c=ConfigStore.get();
        assertFalse(c.cooldowns.nearCrosshair);assertFalse(c.inventorySearch);assertFalse(c.screenshotActions);assertFalse(c.hudAutoReadability);
        assertTrue(c.cooldowns.enabled);assertFalse(c.hudMenuEffects);assertEquals(.73,c.cooldowns.position.x);
        c.cooldowns.nearCrosshair=c.inventorySearch=c.screenshotActions=c.hudAutoReadability=true;ConfigStore.save();ConfigStore.init(directory);c=ConfigStore.get();
        assertTrue(c.cooldowns.nearCrosshair&&c.inventorySearch&&c.screenshotActions&&c.hudAutoReadability);
        assertEquals(.73,c.cooldowns.position.x);assertEquals(1.4,c.cooldowns.position.scale);
    }
}
