package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoordinateParserTest {
    @Test void recognisesAxesAndMissingYWithExactTextRanges() {
        String text = "Meet here X: -120, Y: 64, Z: +360 please";
        var first = CoordinateParser.find(text).getFirst();
        assertEquals(-120, first.x()); assertEquals(64, first.y()); assertEquals(360, first.z());
        assertEquals("X: -120, Y: 64, Z: +360", text.substring(first.start(), first.end()));
        var pair = CoordinateParser.find("x=-3; z=800").getFirst();
        assertEquals(-3, pair.x()); assertNull(pair.y()); assertEquals(800, pair.z());
    }
    @Test void recognisesExplicitEnglishAndRussianLabels() {
        for (String label : new String[]{"Координаты", "коорды", "корды", "coords", "coordinates", "xyz"}) {
            var parsed = CoordinateParser.find(label + ": 123 65 -456").getFirst();
            assertEquals(123, parsed.x()); assertEquals(65, parsed.y()); assertEquals(-456, parsed.z());
        }
        var pair = CoordinateParser.find("coords: 123, -456").getFirst();
        assertEquals(123, pair.x()); assertNull(pair.y()); assertEquals(-456, pair.z());
    }
    @Test void rejectsChatNoiseDatesVersionPartialTokensAndOutOfBounds() {
        for (String invalid : new String[]{"2026-10-14", "Minecraft 1.21.11", "2026/10/14", "123 64 456 789",
                "x: 1.5 y: 64 z: 12", "x: 30000001 z: 0", "x: 1 y: 2049 z: 2", "x:999999999 z:1",
                "max:1 y:2 z:3", "http://example/x:1 y:2 z:3", "coords:2026-10-14", "x:1 z:2items"})
            assertTrue(CoordinateParser.find(invalid).isEmpty(), invalid);
    }
    @Test void acceptsPlainBracketedAndCommaTriplesButNotPartialDecimals() {
        for (String value : new String[]{"120 64 -350", "[120, 64, -350]", "Meet at (120 64 -350)!"}) {
            var parsed = CoordinateParser.find(value).getFirst();
            assertEquals(120, parsed.x()); assertEquals(64, parsed.y()); assertEquals(-350, parsed.z());
        }
        assertTrue(CoordinateParser.find("1.2 64 -350").isEmpty());
        assertTrue(CoordinateParser.find("1 2 3.4").isEmpty());
        assertTrue(CoordinateParser.find("version 1.21.11 and 12/03/2026").isEmpty());
    }
    @Test void allowsBoundsAndLimitsWorkForUntrustedMessages() {
        assertEquals(1, CoordinateParser.find("x:-30000000 y:-2048 z:30000000").size());
        assertEquals(CoordinateParser.MAX_MATCHES, CoordinateParser.find("x:1 z:2; ".repeat(20)).size());
        assertTrue(CoordinateParser.find("x:1 z:2" + " ".repeat(CoordinateParser.MAX_TEXT)).isEmpty());
        assertTrue(CoordinateParser.find(null).isEmpty());
    }
    @Test void preservesOrderingOfMultipleSyntaxes() {
        var all = CoordinateParser.find("coords: 1 2 3; meet x:10 z:20; coordinates: -5 60 -8");
        assertEquals(3, all.size());
        assertEquals(1, all.get(0).x()); assertEquals(10, all.get(1).x()); assertEquals(-5, all.get(2).x());
    }
}
