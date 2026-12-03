package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AspectRatioSettingsTest {
    @Test void disabledAndNativePreserveActualWindowRatio() {
        var s = new AspectRatioSettings();
        assertEquals(2.4f, s.ratio(2.4f));
        s.enabled = true; s.preset = "NATIVE";
        assertEquals(1.25f, s.ratio(1.25f));
    }
    @Test void fourThreeOnWidescreenProducesWiderObjectsWithoutChangingVerticalProjection() {
        var s = new AspectRatioSettings(); s.enabled = true;
        double horizontalScale = (16. / 9) / s.ratio(16f / 9);
        assertEquals(4. / 3, horizontalScale, .000001);
        s.preset = "5:4"; assertEquals(1.25, s.ratio(16f / 9), .000001);
    }
    @Test void malformedImportedSettingsNeverCreateAnInvalidProjection() {
        var s = new AspectRatioSettings(); s.enabled = true; s.preset = "CUSTOM";
        s.customWidth = Double.NaN; s.customHeight = 0; s.sanitize();
        assertTrue(Float.isFinite(s.ratio(1)) && s.ratio(1) > 0);
        s.customWidth = 64; s.customHeight = 1; assertEquals(4, s.ratio(1));
        s.customWidth = 1; s.customHeight = 64; assertEquals(.25, s.ratio(1));
        s.preset = null; s.sanitize(); assertEquals("4:3", s.preset);
    }
}
