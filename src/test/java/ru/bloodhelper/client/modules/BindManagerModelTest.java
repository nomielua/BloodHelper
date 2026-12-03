package ru.bloodhelper.client.modules;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BindManagerModelTest {
    private static BindManagerModel.Binding binding(String id, String label, String category, String key, String defaultKey, boolean own) {
        return new BindManagerModel.Binding(id, label, category, key, defaultKey, key, own, key.equals("key.keyboard.unknown"));
    }
    @Test void unboundMappingsNeverConflict() {
        var rows = List.of(binding("pause", "Pause", "Music", "key.keyboard.unknown", "key.keyboard.unknown", true),
                binding("next", "Next", "Music", "key.keyboard.unknown", "key.keyboard.n", true));
        assertTrue(BindManagerModel.conflicts(rows).isEmpty());
    }
    @Test void conflictFindsOtherModsAndAllMembersOfAKeyGroup() {
        var rows = List.of(binding("menu", "Menu", "BLOODHELPER", "key.keyboard.g", "key.keyboard.right.shift", true),
                binding("other", "Map", "Another mod", "key.keyboard.g", "key.keyboard.m", false),
                binding("default", "Native", "Minecraft", "key.keyboard.g", "key.keyboard.g", false));
        var found = BindManagerModel.conflicts(rows);
        assertEquals(List.of("other", "default"), found.get("menu"));
        assertEquals(List.of("menu", "default"), found.get("other"));
        assertEquals(List.of("menu", "other"), found.get("default"));
    }
    @Test void defaultsFromTwoModsStillConflict() {
        var rows = List.of(binding("native.a", "A", "Native", "key.keyboard.f3", "key.keyboard.f3", false),
                binding("native.b", "B", "Native", "key.keyboard.f3", "key.keyboard.f3", false));
        assertEquals(2, BindManagerModel.conflicts(rows).size());
    }
    @Test void exactVanillaDebugChordsUseTheirActualModifierContext() {
        var rows = List.of(binding("key.debug.modifier", "Debug modifier", "Debug", "key.keyboard.f3", "key.keyboard.f3", false),
                binding("key.debug.overlay", "Overlay", "Debug", "key.keyboard.f3", "key.keyboard.f3", false),
                binding("key.debug.showHitboxes", "Hitboxes", "Debug", "key.keyboard.b", "key.keyboard.b", false),
                binding("key.other.map", "Map", "Other mod", "key.keyboard.b", "key.keyboard.b", false),
                binding("key.debug.crash", "Crash", "Debug", "key.keyboard.c", "key.keyboard.c", false),
                binding("key.debug.copyLocation", "Location", "Debug", "key.keyboard.c", "key.keyboard.c", false));
        assertTrue(BindManagerModel.conflicts(rows).isEmpty());
        var replacement = new java.util.ArrayList<>(rows);
        replacement.add(binding("key.second.map", "Second map", "Other mod", "key.keyboard.b", "key.keyboard.b", false));
        assertEquals(2, BindManagerModel.conflicts(replacement).size());
        assertEquals(List.of("key.second.map"), BindManagerModel.conflicts(replacement).get("key.other.map"));
    }
    @Test void mouseAndScancodeIdentitiesAreNotConfusedWithKeyboardCodes() {
        var rows = List.of(binding("mouse.a", "Mouse A", "A", "key.mouse.4", "key.keyboard.unknown", true),
                binding("mouse.b", "Mouse B", "B", "key.mouse.4", "key.keyboard.unknown", false),
                binding("scan", "Scancode", "C", "scancode.4", "key.keyboard.unknown", false),
                binding("key", "Keyboard", "D", "key.keyboard.4", "key.keyboard.unknown", false));
        var found = BindManagerModel.conflicts(rows);
        assertEquals(2, found.size()); assertEquals(List.of("mouse.b"), found.get("mouse.a"));
        assertFalse(found.containsKey("scan")); assertFalse(found.containsKey("key"));
    }
    @Test void filtersSearchNamesCategoriesKeysAndIdsWithoutLosingExternalConflicts() {
        var rows = List.of(binding("key.bloodhelper.pause", "Музыка: пауза", "BLOODHELPER", "key.mouse.4", "key.keyboard.unknown", true),
                binding("key.other.map", "Map", "World tools", "key.mouse.4", "key.keyboard.m", false),
                binding("key.jump", "Прыжок", "Movement", "key.keyboard.space", "key.keyboard.space", false));
        var conflicts = BindManagerModel.conflicts(rows);
        assertEquals(1, BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.BLOODHELPER, "МУЗЫКА").size());
        assertEquals(2, BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.CONFLICTS, "").size());
        assertEquals(List.of(rows.get(1)), BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.ALL, " world "));
        assertEquals(List.of(rows.get(2)), BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.ALL, "key.jump"));
        assertEquals(2, BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.ALL, "mouse.4").size());
        assertTrue(BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.BLOODHELPER, "other.map").isEmpty());
        assertEquals(rows, BindManagerModel.filter(rows, conflicts, BindManagerModel.Filter.ALL, null));
    }
}
