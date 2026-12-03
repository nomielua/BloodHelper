package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SizeWaypointsSettingsTest {
    @Test void migrationPreservesExistingPositionsAndKeepsNewTimerOff() {
        var c = new Gson().fromJson("{\"waypoints\":{\"enabled\":true,\"position\":{\"x\":0.23,\"y\":0.48,\"scale\":0.8}}}", ClientConfig.class);
        c.sanitize(); assertFalse(c.sizeTimer.enabled); assertTrue(c.waypoints.enabled);
        assertEquals(.23, c.waypoints.position.x); assertEquals(.48, c.waypoints.position.y);
        assertEquals(30, c.sizeTimer.enlargedSeconds); assertEquals(25, c.sizeTimer.reducedSeconds);
        assertTrue(c.waypoints.showWorld); assertTrue(c.waypoints.showList);
    }
    @Test void malformedValuesAreBoundedAndAppearanceDoesNotEnableTimer() throws Exception {
        var c = new ClientConfig(); c.sizeTimer.enlargedSeconds = -1; c.sizeTimer.reducedSeconds = 9999;
        c.waypoints.pingSeconds = Integer.MAX_VALUE; c.waypoints.worldScale = Double.NaN;
        c.sanitize(); assertEquals(1, c.sizeTimer.enlargedSeconds); assertEquals(120, c.sizeTimer.reducedSeconds);
        assertEquals(120, c.waypoints.pingSeconds); assertEquals(1, c.waypoints.worldScale);
        c.sizeTimer.enabled = true; c.sizeTimer.position.x = .8;
        var restored = AppearancePreset.decode(AppearancePreset.capture(c).encode()).preview(new ClientConfig());
        assertFalse(restored.sizeTimer.enabled); assertEquals(.8, restored.sizeTimer.position.x);
    }
}
