package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeathScreenshotSettingsTest {
    @Test void defaultIsOffAndGalleryLimitIsBoundedWithoutFileRetentionSetting() {
        var config = new DeathScreenshotSettings();
        assertFalse(config.enabled); assertTrue(config.notifySaved); assertEquals(100, config.galleryLimit);
        config.galleryLimit = Integer.MIN_VALUE; config.sanitize(); assertEquals(10, config.galleryLimit);
        config.galleryLimit = Integer.MAX_VALUE; config.sanitize(); assertEquals(200, config.galleryLimit);
    }
}
