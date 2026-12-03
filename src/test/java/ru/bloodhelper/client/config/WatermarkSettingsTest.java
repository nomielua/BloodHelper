package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WatermarkSettingsTest {
    private final Gson gson = new Gson();

    @Test void newAndMissingConfigurationsStartCenteredAtTopAsOneDisabledIsland() {
        for (String json : new String[]{"{}", "{\"watermark\":null}"}) {
            var c = gson.fromJson(json, ClientConfig.class); c.sanitize();
            assertFalse(c.watermark.enabled);
            assertFalse(c.watermark.showCoordinates);
            assertEquals("GROUPED", c.watermark.layout);
            assertEquals("CENTER", c.watermark.alignment);
            assertEquals(.5, c.watermark.position.x);
            assertEquals(.02, c.watermark.position.y);
            assertEquals(ClientConfig.DEFAULT_HUD_SCALE, c.watermark.position.scale);
            assertFalse(c.watermark.bottom);
        }
    }

    @Test void onlyTheUnchangedLegacyPlacementMovesAndOnlyOnce() {
        var c = gson.fromJson("""
                {"watermark":{"enabled":true,"panelVersion":1,"alignment":"LEFT","bottom":false,
                  "position":{"x":0.02,"y":0.02,"scale":0.65}}}
                """, ClientConfig.class);
        c.sanitize();
        assertTrue(c.watermark.enabled);
        assertEquals(.5, c.watermark.position.x);
        assertEquals("CENTER", c.watermark.alignment);
        assertEquals(1, c.watermark.placementVersion);
        c.watermark.position.x = .02; c.watermark.alignment = "LEFT";
        var restored = gson.fromJson(gson.toJson(c), ClientConfig.class); restored.sanitize();
        assertEquals(.02, restored.watermark.position.x);
        assertEquals("LEFT", restored.watermark.alignment);
    }

    @Test void legacyCustomPositionScaleAndAnchorsArePreserved() {
        for (String pose : new String[]{
                "\"alignment\":\"RIGHT\",\"bottom\":true,\"position\":{\"x\":0.7,\"y\":0.15,\"scale\":1.2}",
                "\"alignment\":\"LEFT\",\"bottom\":false,\"position\":{\"x\":0.02,\"y\":0.02,\"scale\":1.4}",
                "\"alignment\":\"LEFT\",\"bottom\":false,\"position\":{\"x\":0.12,\"y\":0.02,\"scale\":0.65}"}) {
            var c = gson.fromJson("{\"watermark\":{" + pose + "}}", ClientConfig.class);
            var position = c.watermark.position;
            double x = position.x, y = position.y, scale = position.scale;
            String anchor = c.watermark.alignment; boolean bottom = c.watermark.bottom;
            c.sanitize();
            assertSame(position, c.watermark.position);
            assertEquals(x, position.x); assertEquals(y, position.y); assertEquals(scale, position.scale);
            assertEquals(anchor, c.watermark.alignment); assertEquals(bottom, c.watermark.bottom);
        }
    }

    @Test void separateLayoutAndCustomChoicesSurviveSaveLoadWithoutEnablingAnything() {
        var c = new ClientConfig(); c.sanitize();
        c.watermark.layout = "SEPARATE"; c.watermark.background = false;
        c.watermark.text = "My | Client"; c.watermark.showPing = false; c.watermark.showCoordinates = true;
        c.watermark.position.x = .76; c.watermark.position.scale = 1.35;
        var restored = gson.fromJson(gson.toJson(c), ClientConfig.class); restored.sanitize();
        assertFalse(restored.watermark.enabled); assertFalse(restored.watermark.background);
        assertEquals("SEPARATE", restored.watermark.layout);
        assertEquals("My | Client", restored.watermark.text); assertFalse(restored.watermark.showPing);
        assertTrue(restored.watermark.showCoordinates);
        assertEquals(.76, restored.watermark.position.x); assertEquals(1.35, restored.watermark.position.scale);
        restored.watermark.layout = null; restored.sanitize();
        assertEquals("GROUPED", restored.watermark.layout);
    }
}
