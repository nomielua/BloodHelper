package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RenderQualitySettingsTest {
    @Test void balancedKeepsNineTapsButProcessesOneQuarterOfHighPixels() {
        var quality = new RenderQualitySettings();
        assertFalse(quality.diagnostics);
        assertEquals(9, quality.blurTaps());
        assertTrue(quality.dispersion());
        long balanced = quality.blurPixels(1920, 1080, 6);
        assertEquals(2L * 480 * 270, balanced);
        quality.glassQuality = "HIGH";
        assertEquals(4 * balanced, quality.blurPixels(1920, 1080, 6));
        quality.glassQuality = "LOW";
        assertEquals(balanced, quality.blurPixels(1920, 1080, 6));
        assertEquals(5, quality.blurTaps());
        assertFalse(quality.dispersion());
    }

    @Test void zeroBlurNeverAllocatesBlurWorkAndOddSizesMatchGpuMipSizes() {
        var quality = new RenderQualitySettings();
        for (String mode : new String[]{"LOW", "BALANCED", "HIGH"}) {
            quality.glassQuality = mode;
            assertEquals(0, quality.blurPixels(1921, 1081, 0));
            assertEquals(0, quality.blurPixels(1921, 1081, Double.NaN));
            assertEquals(0, quality.blurPixels(1921, 1081, -1));
        }
        quality.glassQuality = "BALANCED";
        assertEquals(480, quality.blurWidth(1921));
        assertEquals(270, quality.blurHeight(1081));
    }

    @Test void corruptSettingsSanitizeAndAnimationSpeedMeansFasterAtLargerValues() {
        var quality = new RenderQualitySettings();
        quality.glassQuality = null;
        quality.animationSpeed = Double.NaN;
        quality.sanitize();
        assertEquals("BALANCED", quality.glassQuality);
        assertEquals(160, quality.animationMillis(160));
        quality.animationSpeed = 2;
        assertEquals(80, quality.animationMillis(160));
        quality.animationSpeed = .5;
        assertEquals(320, quality.animationMillis(160));
        quality.animationSpeed = -1;
        quality.sanitize();
        assertEquals(.5, quality.animationSpeed);
    }
}
