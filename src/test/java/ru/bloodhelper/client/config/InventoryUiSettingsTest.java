package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.inventory.InventoryUiDrag;
import static org.junit.jupiter.api.Assertions.*;

class InventoryUiSettingsTest {
    @Test void draggingPersistsAcrossConfigRoundTripAndAdaptsToResolution() {
        var p = new InventoryUiSettings.Position();
        var drag = new InventoryUiDrag();
        drag.begin(p, 102, 30, 100, 25, 80, 18);
        assertTrue(drag.move(302, 150, 800, 450));
        assertTrue(drag.end()); assertFalse(drag.move(0, 0, 800, 450));
        assertEquals(300, p.x(100, 800, 80)); assertEquals(145, p.y(25, 450, 18));
        var json = new com.google.gson.Gson();
        var restored = json.fromJson(json.toJson(p), InventoryUiSettings.Position.class);
        assertEquals(p.x(100, 800, 80), restored.x(100, 800, 80));
        assertTrue(restored.x(100, 320, 80) <= 238);
    }
    @Test void edgesStayReachableAndDefaultPositionsFollowInventory() {
        var p = new InventoryUiSettings.Position();
        assertEquals(42, p.x(42, 800, 80)); assertEquals(80, p.x(80, 800, 80));
        p.move(-500, 99999, 320, 240, 190, 200);
        assertEquals(2, p.x(42, 320, 190)); assertEquals(38, p.y(42, 240, 200));
        assertEquals(2, p.y(42, 100, 200));
    }
}
