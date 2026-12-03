package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static org.junit.jupiter.api.Assertions.*;

class DropGuardConfirmationTest {
    private static DropGuardConfirmation<String> guard() { return new DropGuardConfirmation<>(Objects::equals, value -> value); }
    @Test void secondPhysicalPressConfirmsOnlyOnce() {
        var g = guard(); assertFalse(g.confirm("slot0", "sword", 1, 0));
        assertFalse(g.confirm("slot0", "sword", 1, 20));
        assertTrue(g.confirm("slot0", "sword", 2, 30));
        assertFalse(g.confirm("slot0", "sword", 2, 40));
        assertFalse(g.confirm("slot0", "sword", 3, 50));
        assertTrue(g.confirm("slot0", "sword", 4, 60));
    }
    @Test void repeatsNeverRenewExpiredWindow() {
        var g = guard(); assertFalse(g.confirm("slot", "a", 1, 0));
        assertFalse(g.confirm("slot", "a", 1, DropGuardConfirmation.WINDOW_NANOS + 1));
        assertFalse(g.confirm("slot", "a", 2, DropGuardConfirmation.WINDOW_NANOS + 2));
        assertTrue(g.confirm("slot", "a", 3, DropGuardConfirmation.WINDOW_NANOS + 3));
    }
    @Test void differentContextOrStackRequiresFreshPair() {
        var g = guard(); assertFalse(g.confirm("slot0-single", "a:count2", 1, 0));
        assertFalse(g.confirm("slot0-stack", "a:count2", 2, 1));
        assertFalse(g.confirm("slot1-stack", "a:count2", 3, 2));
        assertFalse(g.confirm("slot1-stack", "a:count1", 4, 3));
        assertFalse(g.confirm("other-world", "a:count1", 5, 4));
        assertTrue(g.confirm("other-world", "a:count1", 6, 5));
    }
    @Test void samePhysicalPressCannotRearmChangedTarget() {
        var g = guard(); assertFalse(g.confirm("a", "sword", 1, 0));
        assertFalse(g.confirm("b", "sword", 1, 1));
        assertFalse(g.confirm("b", "sword", 2, 2));
        assertTrue(g.confirm("b", "sword", 3, 3));
    }
    @Test void noInputResetExpiryAndClockRollbackCannotConfirm() {
        var g = guard(); assertFalse(g.confirm("a", "item", 0, 100));
        assertFalse(g.confirm("a", "item", 1, 100));
        assertFalse(g.confirm("a", "item", 2, 99));
        g.reset(); assertFalse(g.confirm("a", "item", 3, 100));
        g.expire(DropGuardConfirmation.WINDOW_NANOS + 101);
        assertFalse(g.confirm("a", "item", 4, DropGuardConfirmation.WINDOW_NANOS + 102));
    }
    @Test void mutableFingerprintIsCopiedAndComparedExactly() {
        var g = new DropGuardConfirmation<List<String>>(Objects::equals, ArrayList::new);
        var values = new ArrayList<>(List.of("item", "2", "damage0"));
        assertFalse(g.confirm("slot", values, 1, 0)); values.set(2, "damage1");
        assertFalse(g.confirm("slot", values, 2, 1));
        assertTrue(g.confirm("slot", values, 3, 2));
    }
    @Test void inputRequiresReleaseAndNewPressNotRepeat() {
        var input = new DropGuardInput();
        input.event(65, REPEAT); assertEquals(0, input.token());
        input.event(65, PRESS); assertEquals(1, input.token());
        input.event(65, PRESS); input.event(65, REPEAT); assertEquals(1, input.token());
        input.event(65, RELEASE); input.event(65, PRESS); assertEquals(2, input.token());
        input.event(Long.MIN_VALUE, PRESS); assertEquals(3, input.token());
        input.event(65, REPEAT); assertEquals(2, input.token(), "Repeating a held key must keep its own token after a mouse press");
        input.reset(); assertEquals(0, input.token());
    }
}
