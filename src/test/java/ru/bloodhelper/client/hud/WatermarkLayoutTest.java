package ru.bloodhelper.client.hud;

import com.google.gson.Gson;
import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.WatermarkSettings;
import static org.junit.jupiter.api.Assertions.*;

class WatermarkLayoutTest {
    private static final ToIntFunction<String> WIDTH = text -> text.codePointCount(0, text.length()) * 5;
    private static final WatermarkText.Snapshot DATA = new WatermarkText.Snapshot(140, 10,
            "private.example.org:25565", false, 24, "12:30", 5025);

    @Test void customPipeIsOneBrandAndPrivacyRemovesTheEntireServerCell() {
        var settings = new WatermarkSettings(); settings.text = "My | Client";
        var parts = WatermarkText.parts(settings, DATA, true, true);
        assertEquals(List.of(WatermarkText.Kind.BRAND, WatermarkText.Kind.FPS, WatermarkText.Kind.PING),
                parts.stream().map(WatermarkText.Part::kind).toList());
        var result = WatermarkLayout.create(parts, 360, WIDTH);
        assertEquals("My | Client", result.cells().getFirst().text());
        assertFalse(result.cells().stream().anyMatch(c -> c.text().contains("private")));
    }

    @Test void fullLongContentWrapsWithoutOverlapsOrEscapingReportedBounds() {
        var settings = new WatermarkSettings(); settings.text = "😀".repeat(48);
        settings.showClock = settings.showSession = settings.showOnline = true;
        var parts = WatermarkText.parts(settings, DATA, false, true);
        for (boolean separate : new boolean[]{false, true}) for (int available : new int[]{80, 160, 240, 360, 440}) {
            var result = WatermarkLayout.create(parts, available, separate, WIDTH);
            assertEquals(separate, result.separate());
            assertEquals(7, result.cells().size()); assertTrue(result.width() <= available);
            for (var cell : result.cells()) {
                assertTrue(cell.x() >= 0 && cell.y() >= 0);
                assertTrue(cell.x() + cell.width() <= result.width());
                assertTrue(cell.y() + WatermarkLayout.HEIGHT <= result.height());
                assertTrue(WIDTH.applyAsInt(cell.text()) + WatermarkLayout.TEXT_X + WatermarkLayout.RIGHT_PAD <= cell.width());
                for (var other : result.cells()) if (cell != other)
                    assertTrue(cell.y() != other.y() || cell.x() + cell.width() <= other.x() || other.x() + other.width() <= cell.x());
            }
            assertTrue(result.cells().getFirst().text().endsWith("…"));
            String brand = result.cells().getFirst().text();
            assertFalse(Character.isHighSurrogate(brand.charAt(brand.length() - 2)));
            for (double scale : new double[]{.35, .65, 1, 2}) for (String anchor : List.of("LEFT", "CENTER", "RIGHT")) {
                var placed = HudLayout.place(320, 180, result.width(), result.height(), scale, .98, .02, anchor, true);
                assertTrue(placed.x() >= 0 && placed.y() >= 0);
                assertTrue(placed.x() + placed.width() <= 320 && placed.y() + placed.height() <= 180);
            }
        }
    }

    @Test void oneIslandHasOuterPaddingWhileSeparateIslandsKeepVisibleGaps() {
        var parts = WatermarkText.parts(new WatermarkSettings(), DATA, false, true);
        var grouped = WatermarkLayout.create(parts, 440, false, WIDTH);
        var separate = WatermarkLayout.create(parts, 440, true, WIDTH);
        assertFalse(grouped.separate()); assertTrue(separate.separate());
        assertEquals(WatermarkLayout.GROUP_PAD, grouped.cells().getFirst().x());
        assertEquals(WatermarkLayout.GROUP_PAD, grouped.cells().getFirst().y());
        assertEquals(0, separate.cells().getFirst().x());
        assertEquals(0, separate.cells().getFirst().y());
        for (int i = 1; i < grouped.cells().size(); i++) {
            var before = grouped.cells().get(i - 1); var next = grouped.cells().get(i);
            if (before.y() == next.y()) assertEquals(before.x() + before.width(), next.x());
        }
        for (int i = 1; i < separate.cells().size(); i++) {
            var before = separate.cells().get(i - 1); var next = separate.cells().get(i);
            if (before.y() == next.y()) assertEquals(before.x() + before.width() + WatermarkLayout.GAP, next.x());
        }
    }

    @Test void ordinaryFpsAndPingUpdatesDoNotShiftNeighbouringCells() {
        var settings = new WatermarkSettings();
        var low = WatermarkText.parts(settings, new WatermarkText.Snapshot(9, 9, "server", false, 0, "", 0), false, true);
        var high = WatermarkText.parts(settings, new WatermarkText.Snapshot(999, 999, "server", false, 0, "", 0), false, true);
        var before = WatermarkLayout.create(low, 360, WIDTH);
        var after = WatermarkLayout.create(high, 360, WIDTH);
        assertEquals(before.width(), after.width()); assertEquals(before.height(), after.height());
        for (int i = 0; i < before.cells().size(); i++) {
            assertEquals(before.cells().get(i).x(), after.cells().get(i).x());
            assertEquals(before.cells().get(i).width(), after.cells().get(i).width());
        }
    }

    @Test void coordinatesHaveTheirOwnCellAndFitBothLayoutsWithoutLeakingWhenHidden() {
        var settings = new WatermarkSettings(); settings.text = "";
        settings.showFps = settings.showPing = settings.showServer = false;
        settings.showCoordinates = true;
        var located = new WatermarkText.Snapshot(140, 10, "", false, 24, "", 0,
                new WatermarkText.Coordinates(-29_999_999, -64, -29_999_999));
        for (boolean separate : new boolean[]{false, true}) {
            var parts = WatermarkText.parts(settings, located, false, false, true);
            var full = WatermarkLayout.create(parts, 440, separate, WIDTH);
            assertEquals(1, full.cells().size());
            assertEquals(WatermarkText.Kind.COORDINATES, full.cells().getFirst().kind());
            assertEquals("X -29999999 · Y -64 · Z -29999999", full.cells().getFirst().text());
            for (int maxWidth : new int[]{80, 160, 240, 440}) {
                var layout = WatermarkLayout.create(parts, maxWidth, separate, WIDTH);
                var cell = layout.cells().getFirst();
                assertTrue(layout.width() <= maxWidth);
                assertTrue(cell.x() + cell.width() <= layout.width());
                assertTrue(WIDTH.applyAsInt(cell.text()) + WatermarkLayout.TEXT_X + WatermarkLayout.RIGHT_PAD <= cell.width());
            }
            var hidden = WatermarkLayout.create(WatermarkText.parts(settings, located, false, true, true), 440, separate, WIDTH);
            assertTrue(hidden.cells().isEmpty()); assertEquals(0, hidden.width()); assertEquals(0, hidden.height());
        }
    }

    @Test void hiddenAllMeansNoPanelNoIconNoSpace() {
        var settings = new WatermarkSettings(); settings.text = "";
        settings.showFps = settings.showPing = settings.showServer = false;
        var result = WatermarkLayout.create(WatermarkText.parts(settings, DATA, false, true), 360, WIDTH);
        assertTrue(result.cells().isEmpty()); assertEquals(0, result.width()); assertEquals(0, result.height());
    }

    @Test void oldTextOnlyConfigGainsPanelOnceAndKeepsUserFieldsAndLaterPanelChoice() {
        var gson = new Gson();
        var config = gson.fromJson("""
                {"watermark":{"enabled":true,"background":false,"text":"My | Client","showFps":false,
                  "alignment":"RIGHT","bottom":true,"position":{"x":0.7,"y":0.15,"scale":1.2}}}
                """, ClientConfig.class);
        config.sanitize();
        assertTrue(config.watermark.background); assertEquals(1, config.watermark.panelVersion);
        assertTrue(config.watermark.enabled); assertFalse(config.watermark.showFps);
        assertEquals("My | Client", config.watermark.text); assertEquals("RIGHT", config.watermark.alignment);
        assertTrue(config.watermark.bottom); assertEquals(.7, config.watermark.position.x);
        assertEquals(.15, config.watermark.position.y); assertEquals(1.2, config.watermark.position.scale);
        config.watermark.background = false;
        var restored = gson.fromJson(gson.toJson(config), ClientConfig.class); restored.sanitize();
        assertFalse(restored.watermark.background);
        assertFalse(new ClientConfig().watermark.enabled);
    }
}
