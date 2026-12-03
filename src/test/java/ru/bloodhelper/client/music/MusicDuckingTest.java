package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.MusicDuckingSettings;
import static org.junit.jupiter.api.Assertions.*;

class MusicDuckingTest {
    @Test void defaultReductionLeavesFortyPercentOfPriorVolume() {
        MusicDuckingSettings settings = new MusicDuckingSettings();
        assertFalse(settings.enabled);
        assertEquals(60, settings.reductionPercent);
        MediaDuckingIntent intent = MediaDuckingIntent.create(8, true, settings.reductionPercent);
        assertEquals(400, intent.remainingThousandths());
        assertEquals(.32, .8 * intent.remainingThousandths() / 1000, .000001);
        assertEquals("duck:8:1:400", intent.encode());
        assertEquals("duck:8:0:400", MediaDuckingIntent.create(8, false, 60).encode());
    }

    @Test void invalidAndExtremePreferencesRemainBounded() {
        MusicDuckingSettings settings = new MusicDuckingSettings();
        settings.reductionPercent = Double.NaN;
        settings.sanitize();
        assertEquals(60, settings.reductionPercent);
        settings.reductionPercent = -10;
        settings.sanitize();
        assertEquals(0, settings.reductionPercent);
        settings.reductionPercent = 150;
        settings.sanitize();
        assertEquals(100, settings.reductionPercent);
        assertEquals("duck:1:1:400", MediaDuckingIntent.create(-8, true, Double.POSITIVE_INFINITY).encode());
        assertEquals(0, MediaDuckingIntent.create(4, true, 150).remainingThousandths());
        assertEquals(1000, MediaDuckingIntent.create(4, true, -20).remainingThousandths());
    }

    @Test void unsupportedPlatformNeverStartsOrChangesAnyAudioTarget() {
        try (MediaService media = new MediaService(MediaBridgePlatform.UNSUPPORTED)) {
            media.setDucking(true, 60, new Object());
            media.setEnabled(true);
            assertFalse(media.isSupported());
            assertEquals("unsupported_os", media.status());
            assertFalse(media.snapshot().canControlVolume());
            assertFalse(media.setVolume(.8));
            media.setDucking(false, 60, null);
            media.setEnabled(false);
            assertFalse(media.isEnabled());
            media.close();
            media.setDucking(true, 60, new Object());
            media.setEnabled(true);
            assertFalse(media.isEnabled());
        }
    }
}
