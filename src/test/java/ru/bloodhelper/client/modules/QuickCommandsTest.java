package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.QuickCommandsSettings;
import static org.junit.jupiter.api.Assertions.*;

class QuickCommandsTest {
    @Test void chatAndCommandsUseVanillaSlashConvention() {
        assertEquals(new QuickCommandAction(false, "GG"), QuickCommandAction.parse(" GG ").orElseThrow());
        assertEquals(new QuickCommandAction(true, "spawn"), QuickCommandAction.parse(" /spawn ").orElseThrow());
        assertEquals(new QuickCommandAction(true, "msg Steve GG"), QuickCommandAction.parse("/msg Steve GG").orElseThrow());
        assertEquals(new QuickCommandAction(true, "/wand"), QuickCommandAction.parse("//wand").orElseThrow());
        assertTrue(QuickCommandAction.parse("/   ").isEmpty());
        assertTrue(QuickCommandAction.parse(null).isEmpty());
        assertTrue(QuickCommandAction.parse(" \t ").isEmpty());
    }

    @Test void wheelMatchesFourVisibleSectorsAndRejectsCenterGapsAndOutside() {
        assertEquals(0, QuickCommandWheelState.sector(0, -80));
        assertEquals(1, QuickCommandWheelState.sector(80, 0));
        assertEquals(2, QuickCommandWheelState.sector(0, 80));
        assertEquals(3, QuickCommandWheelState.sector(-80, 0));
        assertEquals(-1, QuickCommandWheelState.sector(0, 0));
        assertEquals(-1, QuickCommandWheelState.sector(30, 20));
        assertEquals(-1, QuickCommandWheelState.sector(70, 70));
        assertEquals(-1, QuickCommandWheelState.sector(-71, 70));
        assertEquals(-1, QuickCommandWheelState.sector(125, 0));
        assertEquals(-1, QuickCommandWheelState.sector(Double.NaN, 0));
    }

    @Test void onlyFirstExplicitNonEmptySelectionCanDispatch() {
        QuickCommandsSettings config = new QuickCommandsSettings();
        config.slots[0].value = "GG";
        config.slots[1].value = "/spawn";
        var wheel = new QuickCommandWheelState(config);
        assertFalse(wheel.finished()); // Opening has no action.
        assertTrue(wheel.select(3).isEmpty());
        assertTrue(wheel.select(-1).isEmpty());
        assertFalse(wheel.finished());
        assertEquals(new QuickCommandAction(false, "GG"), wheel.select(0).orElseThrow());
        assertTrue(wheel.finished());
        assertTrue(wheel.select(0).isEmpty()); // Double click cannot repeat.
        assertTrue(wheel.select(1).isEmpty()); // Nor dispatch a second action.
    }

    @Test void cancellationAndSnapshotProtectFromAccidentalRetargeting() {
        var settings = new QuickCommandsSettings();
        settings.slots[0].label = "Home";
        settings.slots[0].value = "/spawn";
        var wheel = new QuickCommandWheelState(settings);
        settings.slots[0].value = "/other";
        assertEquals("spawn", wheel.action(0).value());
        assertEquals("Home", wheel.label(0));
        wheel.cancel();
        assertTrue(wheel.select(0).isEmpty());
    }

    @Test void malformedConfigurationBecomesExactlyFourSafeSlotsAndStaysOffByDefault() {
        var config = new QuickCommandsSettings();
        assertFalse(config.enabled);
        config.slots = new QuickCommandsSettings.Slot[]{null, new QuickCommandsSettings.Slot(null, "hello\nworld\r\n"),
                new QuickCommandsSettings.Slot("a".repeat(200), "x".repeat(255) + "😀"), null, new QuickCommandsSettings.Slot("extra", "/extra")};
        config.sanitize();
        assertEquals(4, config.slots.length);
        assertEquals("", config.slots[0].value);
        assertEquals("hello world", config.slots[1].value);
        assertEquals(28, config.slots[2].label.length());
        assertEquals(255, config.slots[2].value.length());
        assertFalse(Character.isHighSurrogate(config.slots[2].value.charAt(254)));
        config.slots = null;
        config.sanitize();
        assertEquals(4, config.slots.length);
        for (var slot : config.slots) assertTrue(QuickCommandAction.parse(slot.value).isEmpty());
    }
    @Test void oldLabelOnlySlotsBecomeUsableOnceAndExistingActionsWin() {
        var old = new com.google.gson.Gson().fromJson("""
                {"enabled":true,"slots":[{"label":"/spawn","value":""},
                 {"label":"GG"},{"label":"Home","value":"/home"},null]}
                """, QuickCommandsSettings.class);
        old.sanitize();
        var wheel = new QuickCommandWheelState(old);
        assertEquals(new QuickCommandAction(true, "spawn"), wheel.action(0));
        assertEquals(new QuickCommandAction(false, "GG"), wheel.action(1));
        assertEquals(new QuickCommandAction(true, "home"), wheel.action(2));
        assertNull(wheel.action(3));
        assertEquals(1, old.slotsVersion);
        // Clearing an action in the new editor must stay cleared across saves/reloads.
        old.slots[0].value = "";
        old.sanitize();
        var restored = new com.google.gson.Gson().fromJson(new com.google.gson.Gson().toJson(old), QuickCommandsSettings.class);
        restored.sanitize();
        assertNull(new QuickCommandWheelState(restored).action(0));
        assertEquals("/spawn", restored.slots[0].label);
    }

}
