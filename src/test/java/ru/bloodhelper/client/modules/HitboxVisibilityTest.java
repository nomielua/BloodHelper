package ru.bloodhelper.client.modules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HitboxVisibilityTest {
    @Test void repeatedF3BOnlyTogglesVisibleGeometryWhileModuleRemainsEnabled() {
        var state = new HitboxVisibility();
        assertTrue(state.visible(true));
        assertFalse(state.toggle(true));
        for (int i = 0; i < 100; i++) assertFalse(state.visible(true));
        assertTrue(state.toggle(true)); assertTrue(state.visible(true));
    }
    @Test void manualModuleDisableAndReenableRestoresVisibility() {
        var state = new HitboxVisibility();
        state.toggle(true); assertFalse(state.visible(true));
        assertFalse(state.visible(false)); assertTrue(state.visible(true));
    }
    @Test void disabledModuleDoesNotAcquireHiddenState() {
        var state = new HitboxVisibility();
        assertFalse(state.toggle(false)); assertTrue(state.visible(true));
    }
}
