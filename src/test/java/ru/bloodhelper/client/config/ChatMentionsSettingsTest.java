package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatMentionsSettingsTest {
    @Test void startsDisabledWithQuietBoundedSoundAndIndependentControls() {
        var settings = new ChatMentionsSettings();
        assertFalse(settings.enabled);
        assertTrue(settings.highlight && settings.sound && settings.notification);
        assertEquals(.12, settings.soundVolume);
        assertEquals(3, settings.cooldownSeconds);
        settings.soundVolume = Double.NaN;
        settings.cooldownSeconds = Integer.MIN_VALUE;
        settings.sanitize();
        assertEquals(.12, settings.soundVolume);
        assertEquals(1, settings.cooldownSeconds);
        settings.soundVolume = 50;
        settings.cooldownSeconds = Integer.MAX_VALUE;
        settings.sanitize();
        assertEquals(.5, settings.soundVolume);
        assertEquals(30, settings.cooldownSeconds);
    }
}
