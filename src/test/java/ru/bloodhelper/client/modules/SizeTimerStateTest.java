package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SizeTimerStateTest {
    @Test void joiningDuringEffectDoesNotInventStartTime() {
        var state = new SizeTimerState(); state.observe(2, 100, 30, 25);
        assertFalse(state.snapshot().estimated()); assertTrue(Double.isNaN(state.snapshot().seconds()));
        state.observe(2, 200, 30, 25); assertTrue(Double.isNaN(state.snapshot().seconds()));
    }
    @Test void observedTransitionsCountDownAndEndOnNormalScale() {
        var state = new SizeTimerState(); state.observe(1, 0, 30, 25); assertNull(state.snapshot());
        state.observe(2, 20, 30, 25); assertEquals(30, state.snapshot().seconds());
        state.observe(2, 120, 30, 25); assertEquals(25, state.snapshot().seconds());
        state.observe(.5, 121, 30, 25); assertEquals(25, state.snapshot().seconds());
        assertEquals(SizeTimerState.Size.REDUCED, state.snapshot().size());
        state.observe(1, 125, 30, 25); assertNull(state.snapshot());
    }
    @Test void expiredEstimateDoesNotClaimEffectHasEndedOrLeaveZeroCountdown() {
        var state = new SizeTimerState(); state.observe(1, 0, 1, 1); state.observe(2, 1, 1, 1);
        state.observe(2, 22, 1, 1); assertTrue(state.snapshot().overdue());
        assertTrue(Double.isNaN(state.snapshot().seconds())); assertEquals(0, state.snapshot().remaining());
    }
    @Test void unchangedScaleAndChangingSettingsDoNotRestartCurrentEffect() {
        var state = new SizeTimerState(); state.observe(1, 0, 30, 25); state.observe(2, 20, 30, 25);
        state.observe(2, 100, 60, 60); assertEquals(26, state.snapshot().seconds());
        state.observe(2, 100, 60, 60); assertEquals(26, state.snapshot().seconds()); // paused
    }
    @Test void resetRespawnAndInvalidValuesLoseOldDeadline() {
        var state = new SizeTimerState(); state.observe(1, 0, 30, 25); state.observe(2, 100, 30, 25);
        state.observe(2, 1, 30, 25); assertFalse(state.snapshot().estimated());
        state.observe(Double.NaN, 2, 30, 25); assertNull(state.snapshot());
        state.observe(.5, 3, 30, 25); state.reset(); assertNull(state.snapshot());
    }
}
