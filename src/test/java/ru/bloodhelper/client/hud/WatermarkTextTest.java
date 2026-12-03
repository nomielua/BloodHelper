package ru.bloodhelper.client.hud;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.*;
import static org.junit.jupiter.api.Assertions.*;

class WatermarkTextTest {
    private final WatermarkText.Snapshot data = new WatermarkText.Snapshot(140, 10, "play.example.org:25570", false, 24, "22:30", 5025);
    @Test void defaultsMatchRequestedTextAndStayOff() {
        var settings = new WatermarkSettings();
        assertFalse(settings.enabled); assertTrue(settings.background); assertFalse(settings.showCoordinates);
        assertEquals("BloodHelper | 140 FPS | 10 Ping | play.example.org:25570", WatermarkText.format(settings, data, false, true));
    }
    @Test void allSectionsCanBeHiddenWithoutStraySeparators() {
        var settings = new WatermarkSettings(); settings.text = "Custom";
        settings.showFps = false; settings.showPing = false; settings.showServer = false;
        assertEquals("Custom", WatermarkText.format(settings, data, false, true));
        settings.text = ""; assertEquals("", WatermarkText.format(settings, data, false, true));
    }
    @Test void privacyOmitsServerAndSingleplayerNeverShowsSaveNames() {
        var settings = new WatermarkSettings();
        assertEquals("BloodHelper | 140 FPS | 10 Ping", WatermarkText.format(settings, data, true, true));
        var solo = new WatermarkText.Snapshot(100, -1, "secret-save", true, 1, "", 0);
        assertEquals("BloodHelper | 100 FPS | — Ping | Одиночная игра", WatermarkText.format(settings, solo, false, true));
    }
    @Test void extrasUseTheSuppliedLiveValues() {
        var settings = new WatermarkSettings(); settings.showClock = true; settings.showSession = true; settings.showOnline = true;
        assertEquals("BloodHelper | 140 FPS | 10 Ping | play.example.org:25570 | 22:30 | Сессия 01:23:45 | 24 онлайн",
                WatermarkText.format(settings, data, false, true));
        assertTrue(WatermarkText.format(settings, data, false, false).endsWith("Session 01:23:45 | 24 online"));
        assertEquals("100:00:01", WatermarkText.duration(360001)); assertEquals("00:00:00", WatermarkText.duration(-1));
    }
    @Test void oldNullConfigRepairsAndSettingsSurviveRoundTrip() {
        var gson = new Gson(); var config = gson.fromJson("{\"watermark\":null}", ClientConfig.class); config.sanitize();
        assertNotNull(config.watermark); assertFalse(config.watermark.enabled);
        config.watermark.enabled = true; config.watermark.text = "My Client"; config.watermark.showFps = false;
        config.watermark.showClock = true; config.watermark.position.x = .42; config.watermark.position.scale = .8;
        var read = gson.fromJson(gson.toJson(config), ClientConfig.class); read.sanitize();
        assertTrue(read.watermark.enabled); assertFalse(read.watermark.showFps); assertTrue(read.watermark.showClock);
        assertEquals("My Client", read.watermark.text); assertEquals(.42, read.watermark.position.x); assertEquals(.8, read.watermark.position.scale);
        assertTrue(CombatHudSettings.validKey("watermark"));
        assertTrue(HudWidgets.enabled("watermark", read)); HudWidgets.setEnabled("watermark", read, false); assertFalse(read.watermark.enabled);
    }
    @Test void coordinatesUseSignedBlockValuesAndAreIndependentOfServerPrivacy() {
        var settings = new WatermarkSettings();
        var point = new WatermarkText.Coordinates(-1, -64, -456);
        var located = new WatermarkText.Snapshot(140, 10, "private.example", false, 24, "", 0, point);
        assertFalse(WatermarkText.format(settings, located, false, false, true).contains("X "));
        settings.showCoordinates = true;
        assertTrue(WatermarkText.format(settings, located, true, false, true).endsWith("X -1 · Y -64 · Z -456"));
        assertTrue(WatermarkText.format(settings, located, true, false, false).endsWith("X -1 · Y -64 · Z -456"));
        assertFalse(WatermarkText.format(settings, located, false, true, true).contains("X "));
        assertFalse(WatermarkText.parts(settings, located, false, true, true).stream()
                .anyMatch(part -> part.kind() == WatermarkText.Kind.COORDINATES));
        assertNull(data.coordinates(), "The legacy seven-argument snapshot has no invented position");
        assertFalse(WatermarkText.format(settings, data, false, false, true).contains("X "));
    }
    @Test void disabledHiddenAndPreviewCoordinatesNeverReadTheRealPosition() {
        var settings = new WatermarkSettings();
        java.util.function.Supplier<WatermarkText.Coordinates> forbidden = () -> { throw new AssertionError("Read private coordinates"); };
        assertNull(WatermarkText.coordinates(settings, false, false, forbidden));
        assertNull(WatermarkText.coordinates(settings, false, true, forbidden));
        settings.showCoordinates = true;
        for (boolean preview : new boolean[]{false, true})
            assertNull(WatermarkText.coordinates(settings, true, preview, forbidden));
        assertEquals(new WatermarkText.Coordinates(123, 64, -456), WatermarkText.coordinates(settings, false, true, forbidden));
        var live = new WatermarkText.Coordinates(-12, 70, 456);
        assertSame(live, WatermarkText.coordinates(settings, false, false, () -> live));
        assertNull(WatermarkText.coordinates(settings, false, false, () -> null));
    }
    @Test void streamerCoordinateFlagHidesBothSyntheticAndLiveParts() {
        var config = new ClientConfig(); config.watermark.showCoordinates = true;
        config.streamer.enabled = true; config.streamer.hideCoordinates = true;
        for (boolean preview : new boolean[]{false, true}) {
            var coordinates = WatermarkText.coordinates(config.watermark, config.streamer.hidesCoordinates(), preview,
                    () -> { throw new AssertionError("Position should not be read"); });
            var snapshot = new WatermarkText.Snapshot(140, 10, "server", false, 24, "", 0, coordinates);
            assertFalse(WatermarkText.parts(config.watermark, snapshot, false, config.streamer.hidesCoordinates(), true)
                    .stream().anyMatch(part -> part.kind() == WatermarkText.Kind.COORDINATES));
        }
        config.streamer.hideCoordinates = false;
        assertNotNull(WatermarkText.coordinates(config.watermark, config.streamer.hidesCoordinates(), true, () -> null));
    }
    @Test void namesAreSingleLineBoundedUnicode() {
        assertEquals("Hello", WatermarkSettings.cleanText("§aHe\nllo\u202e"));
        assertEquals("😀".repeat(48), WatermarkSettings.cleanText("😀".repeat(60)));
        assertEquals("BloodHelper", WatermarkSettings.cleanText(null));
    }
}
