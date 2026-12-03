package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NameVisibilitySettingsTest {
    @Test void moduleIsOptInAndSafeModeBlocksItWithoutErasingPreferences() {
        var c = new ClientConfig();
        assertFalse(c.betterNameVisibility.enabled);
        c.betterNameVisibility.enabled = true;
        assertTrue(c.betterNameVisibilityEnabled());
        c.serverSafeMode = true;
        assertFalse(c.betterNameVisibilityEnabled());
        assertFalse(c.serverAllowsModule("betterNameVisibility"));
        c.sanitize(); assertTrue(c.betterNameVisibility.enabled);
        c.serverSafeMode = false; assertTrue(c.betterNameVisibilityEnabled());
    }
    @Test void corruptValuesCannotProduceInvalidScaleOrOpacity() {
        var s = new NameVisibilitySettings(); s.distantScale = Double.NaN;
        s.textOpacity = 1000; s.backgroundOpacity = -20;
        s.sanitize(); assertEquals(.2,s.distantScale); assertEquals(255,s.foreground() >>> 24);
        assertEquals(0,s.background() >>> 24);
        s.distantScale = 2; s.sanitize(); assertEquals(1,s.distantScale);
    }
    @Test void colorAndOpacityCanBeChangedIndependently() {
        var s = new NameVisibilitySettings(); s.textColor = 0xFF123456; s.textOpacity = 50;
        s.backgroundColor = 0xFF654321; s.backgroundOpacity = 0;
        assertEquals(0x80123456,s.foreground()); assertEquals(0x00654321,s.background());
        s.textOpacity = 100; assertEquals(0xFF123456,s.foreground());
    }
    @Test void distantScalingHasStableNearCameraAndInvalidInputBehavior() {
        assertEquals(1,NameVisibilitySettings.scale(.1,1));
        assertEquals(1,NameVisibilitySettings.scale(100,0));
        assertEquals(10,NameVisibilitySettings.scale(100,.5));
        assertEquals(1,NameVisibilitySettings.scale(Double.NaN,.2));
        assertEquals(1,NameVisibilitySettings.scale(100,Double.POSITIVE_INFINITY));
        assertTrue(Float.isFinite(NameVisibilitySettings.scale(Double.MAX_VALUE,1)));
    }
}
