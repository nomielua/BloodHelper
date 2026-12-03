package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ZoomSettingsTest {
    @Test void defaultsAreDisabledHoldModeWithSmoothRelativeScrollZoom() {
        var settings = new ZoomSettings();
        assertFalse(settings.enabled); assertFalse(settings.toggle); assertFalse(settings.rememberZoom);
        assertTrue(settings.scrollEnabled); assertTrue(settings.relativeSensitivity); assertTrue(settings.affectHandFov); assertTrue(settings.relativeViewBobbing);
        assertEquals(2.5, settings.magnification); assertEquals(.35, settings.sensitivity);
        assertEquals(1.5, settings.scrollStep); assertEquals(1, settings.zoomInSeconds); assertEquals(.5, settings.zoomOutSeconds);
    }

    @Test void sanitizingRepairsNonFiniteNumbers() {
        var settings = new ZoomSettings();
        settings.magnification = Double.NaN; settings.sensitivity = Double.POSITIVE_INFINITY;
        settings.scrollStep = Double.NEGATIVE_INFINITY; settings.zoomInSeconds = Double.NaN; settings.zoomOutSeconds = Double.NaN;
        settings.sanitize();
        assertEquals(2.5, settings.magnification); assertEquals(.35, settings.sensitivity);
        assertEquals(1.5, settings.scrollStep); assertEquals(1, settings.zoomInSeconds); assertEquals(.5, settings.zoomOutSeconds);
    }

    @Test void valuesAreBoundedWithoutChangingActivationOrRetention() {
        var settings = new ZoomSettings(); settings.enabled = settings.toggle = settings.rememberZoom = true;
        settings.magnification = -2; settings.sensitivity = 9; settings.scrollStep = -1;
        settings.zoomInSeconds = -1; settings.zoomOutSeconds = 5;
        settings.sanitize();
        assertEquals(2, settings.magnification); assertEquals(1, settings.sensitivity); assertEquals(1.05, settings.scrollStep);
        assertEquals(0, settings.zoomInSeconds); assertEquals(1, settings.zoomOutSeconds);
        settings.magnification = 999; settings.sensitivity = -.1; settings.scrollStep = 9;
        settings.sanitize(); assertEquals(100, settings.magnification); assertEquals(.05, settings.sensitivity); assertEquals(2, settings.scrollStep);
        assertTrue(settings.enabled); assertTrue(settings.toggle); assertTrue(settings.rememberZoom);
    }

    @Test void oldDefaultBundleUpgradesOnceWithoutChangingEnabledState() {
        var gson = new Gson();
        var settings = gson.fromJson("""
            {"enabled":true,"magnification":4,"zoomInSeconds":0.2,"zoomOutSeconds":0.15}
            """, ZoomSettings.class);
        settings.sanitize();
        assertTrue(settings.enabled); assertEquals(2.5, settings.magnification);
        assertEquals(1, settings.zoomInSeconds); assertEquals(.5, settings.zoomOutSeconds);
        settings.magnification = 4; settings.zoomInSeconds = .2; settings.zoomOutSeconds = .15;
        var saved = gson.fromJson(gson.toJson(settings), ZoomSettings.class);
        saved.sanitize();
        assertEquals(4, saved.magnification, "An explicit choice after upgrading must survive saves");
        assertEquals(.2, saved.zoomInSeconds); assertEquals(.15, saved.zoomOutSeconds);
    }

    @Test void customLegacyMagnificationAndTransitionChoicesRemainUnchanged() {
        var gson = new Gson();
        for (String json : new String[]{
                "{\"magnification\":7.5,\"zoomInSeconds\":0.2,\"zoomOutSeconds\":0.15}",
                "{\"magnification\":4,\"zoomInSeconds\":0.4,\"zoomOutSeconds\":0.15}",
                "{\"magnification\":4,\"zoomInSeconds\":0,\"zoomOutSeconds\":0}",
                "{\"magnification\":4,\"zoomInSeconds\":0.2,\"zoomOutSeconds\":0.15,\"rememberZoom\":true}"}) {
            var settings = gson.fromJson(json, ZoomSettings.class);
            double initial = settings.magnification, in = settings.zoomInSeconds, out = settings.zoomOutSeconds;
            settings.sanitize();
            assertEquals(initial, settings.magnification); assertEquals(in, settings.zoomInSeconds);
            assertEquals(out, settings.zoomOutSeconds);
        }
    }
}
