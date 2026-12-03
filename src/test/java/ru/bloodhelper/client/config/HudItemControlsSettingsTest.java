package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudItemControlsSettingsTest {
    @Test void newControlsNeverAlterVanillaWithoutAnOptIn() {
        var s = new HudItemControlsSettings(); s.sanitize();
        assertFalse(s.hotbar.markersEnabled); assertFalse(s.hotbar.keysEnabled);
        assertFalse(s.totem.enabled); assertFalse(s.scoreboard.enabled); assertFalse(s.health.enabled);
        assertFalse(s.titles.enabled); assertFalse(s.actionbar.enabled);
    }
    @Test void corruptAndPartialFilesRecoverAndDoNotProduceInvalidGeometry() {
        var s = new Gson().fromJson("{\"hotbar\":{\"colors\":[1],\"marked\":null,\"keyScale\":999},\"health\":null,\"titles\":null}", HudItemControlsSettings.class);
        s.scoreboard.x = Double.NaN; s.totem.scale = Double.POSITIVE_INFINITY; s.totem.durationTicks = -4;
        s.sanitize();
        assertEquals(9, s.hotbar.colors.length); assertEquals(9, s.hotbar.marked.length);
        assertEquals(1.5, s.hotbar.keyScale); assertNotNull(s.health); assertNotNull(s.titles);
        assertEquals(.5, s.scoreboard.x); assertEquals(1, s.totem.scale); assertEquals(5, s.totem.durationTicks);
    }
    @Test void extremeWindowSizesAndEdgeAnchorsAlwaysKeepContentsInside() {
        var p = new HudItemControlsSettings.Placement();
        for (int w : new int[]{1, 120, 854, 1920}) for (int h : new int[]{1, 80, 480, 1080})
            for (double anchor : new double[]{0, .5, 1}) for (double requestedScale : new double[]{.25, 1, 3}) {
                p.x = anchor; p.y = 1 - anchor; p.scale = requestedScale;
                var box = HudItemControlsSettings.fit(p, w, h, 500, 180);
                assertTrue(box.x() >= 0 && box.y() >= 0);
                assertTrue(box.x() + 500 * box.scale() <= w + .001);
                assertTrue(box.y() + 180 * box.scale() <= h + .001);
            }
    }
    @Test void independentAppearanceChoicesSurviveSaving() {
        var s = new HudItemControlsSettings(); s.hotbar.keysEnabled = true; s.hotbar.colors[4] = 0xAABBCC;
        s.health.enabled = true; s.health.style = HudItemControlsSettings.HealthStyle.BAR;
        s.actionbar.x = .2; s.actionbar.enabled = true; s.titles.scale = .75; s.totem.durationTicks = 17;
        var restored = new Gson().fromJson(new Gson().toJson(s), HudItemControlsSettings.class); restored.sanitize();
        assertTrue(restored.hotbar.keysEnabled); assertFalse(restored.hotbar.markersEnabled);
        assertEquals(0xAABBCC, restored.hotbar.colors[4]); assertEquals(HudItemControlsSettings.HealthStyle.BAR, restored.health.style);
        assertEquals(.2, restored.actionbar.x); assertEquals(.75, restored.titles.scale); assertEquals(17, restored.totem.durationTicks);
    }
}
