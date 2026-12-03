package ru.bloodhelper.client.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.bloodhelper.client.modules.WaypointMath;
import static org.junit.jupiter.api.Assertions.*;

class WaypointSettingsTest {
    @TempDir Path temporary;

    private static WaypointSettings.Entry entry(String server, String name) {
        var entry = new WaypointSettings.Entry(); entry.scope = WaypointMath.remoteScope(server); entry.name = name;
        entry.x = 32; entry.y = 70; entry.z = -45; entry.color = 0xFFAACC77; return entry;
    }

    @Test void defaultsStayOffAndMalformedEntriesCannotCrossScopes() {
        var settings = new WaypointSettings();
        assertFalse(settings.enabled); assertTrue(settings.entries.isEmpty());
        settings.position = null; settings.entries = null; settings.sanitize();
        assertNotNull(settings.position); assertNotNull(settings.entries);
        var valid = entry("one.test", "Base");
        var invalidScope = entry("one.test", "Bad"); invalidScope.scope = "";
        var invalidDimension = entry("one.test", "Bad"); invalidDimension.dimension = "../unknown";
        var invalidPosition = entry("one.test", "Bad"); invalidPosition.x = Integer.MAX_VALUE;
        settings.entries = new ArrayList<>(java.util.Arrays.asList(null, invalidScope, valid, invalidDimension, invalidPosition));
        settings.sanitize(); assertEquals(List.of(valid), settings.entries);
    }

    @Test void duplicateIdsAreRepairedWithoutDiscardingDifferentPlaces() {
        var settings = new WaypointSettings();
        var first = entry("one.test", "A"); var second = entry("two.test", "B"); second.id = first.id;
        settings.entries.addAll(List.of(first, second)); settings.sanitize();
        assertEquals(2, settings.entries.size()); assertNotEquals(first.id, second.id);
        assertNotEquals(first.scope, second.scope);
    }

    @Test void limitsAndCoordinatesAreValidatedWithoutOverflow() {
        var settings = new WaypointSettings(); settings.maxVisible = 999;
        settings.position.scale = Double.NaN; settings.position.x = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 300; i++) settings.entries.add(entry("one.test", "#" + i));
        settings.sanitize(); assertEquals(256, settings.entries.size()); assertEquals(8, settings.maxVisible);
        assertEquals(.65, settings.position.scale); assertEquals(.02, settings.position.x);
        assertFalse(WaypointSettings.validCoordinates(Integer.MIN_VALUE, 64, 0));
        assertTrue(WaypointSettings.validCoordinates(-30_000_000, -2048, 30_000_000));
    }

    @Test void labelCleaningPreservesUnicodeWithoutControlCharactersOrBrokenPairs() {
        assertEquals("База", WaypointSettings.cleanName("  База\n\r "));
        String name = "🧭".repeat(70); String clean = WaypointSettings.cleanName(name);
        assertEquals(48, clean.codePointCount(0, clean.length()));
        assertTrue(Character.isSurrogatePair(clean.charAt(0), clean.charAt(1)));
        assertEquals("Waypoint", WaypointSettings.cleanName("\n\r"));
    }

    @Test void saveAndProfileRoundTripPreserveVisibilityColourAndWorldScope() throws Exception {
        ConfigStore.init(temporary);
        var source = entry("one.test", "Дом"); source.visible = false;
        ConfigStore.get().waypoints.enabled = true; ConfigStore.get().waypoints.entries.add(source);
        ConfigStore.requestSave(); ConfigStore.flush(); ConfigStore.init(temporary);
        var restored = ConfigStore.get().waypoints.entries.getFirst();
        assertEquals(source.id, restored.id); assertEquals(source.scope, restored.scope);
        assertEquals("Дом", restored.name); assertFalse(restored.visible); assertEquals(source.color, restored.color);
        assertEquals(-45, restored.z); assertTrue(ConfigStore.get().waypoints.enabled);
        ConfigStore.saveProfile("Метки");
        ConfigStore.get().waypoints.entries.clear(); ConfigStore.get().waypoints.enabled = false;
        assertTrue(ConfigStore.loadProfile("Метки")); assertEquals(1, ConfigStore.get().waypoints.entries.size());
        assertEquals(source.scope, ConfigStore.get().waypoints.entries.getFirst().scope);
    }
}
