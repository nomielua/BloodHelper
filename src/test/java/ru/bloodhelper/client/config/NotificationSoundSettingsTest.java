package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.config.NotificationSoundSettings.Event.*;

class NotificationSoundSettingsTest {
    @Test void newSettingsPreserveLegacySoundsAndSilenceUntilExplicitlyEnabled() {
        var settings = new NotificationSoundSettings();
        assertFalse(settings.enabled);
        assertEquals(.12f, settings.volume(CHAT_VIOLATION, .12f));
        assertEquals(0, settings.volume(REMINDER, 0));
        assertEquals(0, settings.volume(ITEM, Float.NaN));
    }
    @Test void eventsHaveIndependentVolumeMuteAndSound() {
        var settings = new NotificationSoundSettings(); settings.enabled = true;
        settings.choice(REMINDER).volume = 60;
        settings.choice(COMMAND_RESULT).silent = true;
        assertEquals(.6f, settings.volume(REMINDER, 0));
        assertEquals(0, settings.volume(COMMAND_RESULT, .9f));
        assertEquals(.18f, settings.volume(PLAYER_RETURN, 0));
        assertNotSame(settings.choice(REMINDER), settings.choice(PLAYER_RETURN));
    }
    @Test void corruptConfigurationHasBoundedKnownEventsAndSoundChoices() {
        var settings = new NotificationSoundSettings();
        settings.choice(ITEM).sound = "../../not-a-sound"; settings.choice(ITEM).volume = 800;
        settings.events.put("unknown", new NotificationSoundSettings.Choice());
        settings.events.put(ARMOR.name(), null);
        settings.sanitize();
        assertEquals(1, settings.events.size());
        assertEquals(100, settings.choice(ITEM).volume);
        assertEquals(NotificationSoundSettings.SOUNDS.getFirst(), settings.choice(ITEM).sound);
        settings.events = null; assertDoesNotThrow(settings::sanitize);
    }
}
