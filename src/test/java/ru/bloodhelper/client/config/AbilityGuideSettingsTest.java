package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AbilityGuideSettingsTest {
    private static AbilityGuideSettings.Entry entry(int number, String name) {
        var entry = new AbilityGuideSettings.Entry();
        entry.id = "%064x".formatted(number); entry.name = name; entry.itemId = "minecraft:diamond_sword";
        entry.description = new ArrayList<>(List.of("Server ability description")); return entry;
    }

    @Test void refreshingAnItemReplacesItsServerDescriptionButPreservesManualNotes() {
        var settings = new AbilityGuideSettings();
        var original = entry(1, "Легендарка"); original.notes = "Моя заметка: использовать после рывка";
        settings.remember(original);
        var fresh = entry(1, "Обновлённое название");
        fresh.description = new ArrayList<>(List.of("Новое описание", "Новое управление"));
        fresh.itemId = "minecraft:mace"; fresh.notes = "Not a manual user note";
        var refreshed = settings.remember(fresh);
        assertSame(original, refreshed); assertEquals(1, settings.entries.size());
        assertEquals("Моя заметка: использовать после рывка", refreshed.notes);
        assertEquals(fresh.description, refreshed.description); assertNotSame(fresh.description, refreshed.description);
        assertEquals("Обновлённое название", refreshed.name); assertEquals("minecraft:mace", refreshed.itemId);
        fresh.description.add("Later mutation"); assertEquals(2, refreshed.description.size());
    }

    @Test void newEntriesAreNewestFirstAndNotebookNeverExceedsSixtyFour() {
        var settings = new AbilityGuideSettings();
        for (int index = 1; index <= 80; index++) settings.remember(entry(index, "Item " + index));
        assertEquals(64, settings.entries.size());
        assertEquals("Item 80", settings.entries.getFirst().name);
        assertEquals("Item 17", settings.entries.getLast().name);
        settings.sanitize(); assertEquals(64, settings.entries.size());
    }

    @Test void sanitizerBoundsDescriptionsNotesAndEntriesWithoutChangingEnabledChoice() {
        var settings = new AbilityGuideSettings(); settings.enabled = true;
        var valid = entry(1, "Valid"); valid.description = new ArrayList<>();
        for (int index = 0; index < 90; index++) valid.description.add(index == 0 ? null : "x".repeat(900));
        valid.notes = "n".repeat(500); valid.itemId = "../invalid";
        var duplicate = entry(1, "Duplicate"); var invalid = entry(2, "Bad"); invalid.id = "unknown";
        settings.entries = new ArrayList<>(Arrays.asList(null, invalid, valid, duplicate, entry(3, "  ")));
        settings.sanitize();
        assertTrue(settings.enabled); assertEquals(List.of(valid), settings.entries);
        assertEquals(64, valid.description.size()); assertEquals("", valid.description.getFirst());
        assertEquals(512, valid.description.get(1).length()); assertEquals(384, valid.notes.length());
        assertEquals("minecraft:air", valid.itemId);
        settings.entries = null; settings.sanitize(); assertTrue(settings.entries.isEmpty());
    }

    @Test void unicodeIsPreservedWithoutDanglingSurrogatesAtLengthBoundaries() {
        assertEquals("Легендарка", AbilityGuideSettings.clean("§cЛегендарка\n", 128));
        String pair = "🗡";
        assertEquals("a", AbilityGuideSettings.clean("a" + pair, 2));
        assertEquals("a" + pair, AbilityGuideSettings.clean("a" + pair, 3));
        assertEquals("", AbilityGuideSettings.clean(null, 128));
        assertEquals("", AbilityGuideSettings.clean("Text", 0));
        assertEquals("", AbilityGuideSettings.clean("\uD800\uDC00", 1));
        assertEquals("AB", AbilityGuideSettings.clean("A\uD800B\uDC00", 128));
    }
}
