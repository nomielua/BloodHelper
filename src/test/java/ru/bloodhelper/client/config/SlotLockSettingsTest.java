package ru.bloodhelper.client.config;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SlotLockSettingsTest {
    @Test void hidingHintKeepsLocksAndPersistsIndependently() {
        var s = new SlotLockSettings(); s.enabled = true; s.toggle(4); s.showHint = false;
        var copy = new Gson().fromJson(new Gson().toJson(s), SlotLockSettings.class); copy.sanitize();
        assertFalse(copy.showHint); assertTrue(copy.locked(4));
        assertTrue(new Gson().fromJson("{\"enabled\":true,\"slots\":[4]}", SlotLockSettings.class).showHint);
    }
    @Test void stableInventoryPositionsPersistAndDisablingRetainsSelection() {
        var s = new SlotLockSettings(); s.toggle(0); s.toggle(35); s.toggle(39); s.toggle(40);
        assertFalse(s.locked(0)); s.enabled = true;
        var copy = new Gson().fromJson(new Gson().toJson(s), SlotLockSettings.class); copy.sanitize();
        for (int i : new int[]{0,35,39,40}) assertTrue(copy.locked(i));
        assertFalse(copy.locked(36)); copy.toggle(0); assertFalse(copy.locked(0));
        copy.enabled = false; assertFalse(copy.locked(40)); assertTrue(copy.slots.contains(40));
    }
    @Test void foreignMenuAndMalformedSlotIdsCannotBecomePlayerLocks() {
        var s = new Gson().fromJson("{\"enabled\":true,\"slots\":[null,-999,-1,0,0,40,41,999]}", SlotLockSettings.class);
        s.sanitize(); assertEquals(java.util.Set.of(0,40),s.slots);
        s.toggle(41); s.toggle(-999); assertEquals(2,s.slots.size());
        s.slots = null; s.sanitize(); assertTrue(s.slots.isEmpty());
    }
}
