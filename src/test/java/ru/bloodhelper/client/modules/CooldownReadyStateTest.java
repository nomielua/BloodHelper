package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CooldownReadyStateTest {
    @Test void naturalExpiryAlertsOnceAndSeveralGroupsCanFinishTogether() {
        var state = new CooldownReadyState();
        state.started("a", 5, 20, 20); state.started("b", 5, 20, 20);
        assertTrue(state.naturallyEnded("a", 25));
        assertFalse(state.naturallyEnded("a", 25));
        assertTrue(state.naturallyEnded("b", 25)); assertEquals(0, state.size());
    }
    @Test void explicitCancelIsNeverReadyEvenAtTheExactExpiryTick() {
        var state = new CooldownReadyState(); state.started("a", 5, 20, 20);
        state.cancelled("a"); assertFalse(state.naturallyEnded("a", 25));
    }
    @Test void extendingTheSameGroupReplacesTheOriginalCycle() {
        var state = new CooldownReadyState(); state.started("a", 0, 20, 20);
        state.started("a", 10, 40, 20);
        assertTrue(state.naturallyEnded("a", 50));
        state.started("a", 60, 20, 20); assertTrue(state.naturallyEnded("a", 80));
    }
    @Test void ShortOrZeroDurationRefreshCancelsAnOlderQualifyingCycle() {
        var state = new CooldownReadyState(); state.started("a", 0, 40, 20);
        state.started("a", 5, 1, 20); assertFalse(state.naturallyEnded("a", 6));
        state.started("a", 0, 40, 20); state.started("a", 5, 0, 0);
        assertFalse(state.naturallyEnded("a", 5));
        state.started("a", 10, 1, 0); assertTrue(state.naturallyEnded("a", 11));
    }
    @Test void ResetDropsOldConnectionAndProfileTimers() {
        var state = new CooldownReadyState(); state.started("a", 0, 20, 20);
        state.reset(); assertFalse(state.naturallyEnded("a", 20));
    }
    @Test void ClockWrapJumpsAndPrematureNativeRemovalCannotReportReady() {
        var state = new CooldownReadyState();
        state.started("a", Integer.MAX_VALUE - 2, 20, 0);
        assertFalse(state.naturallyEnded("a", Integer.MIN_VALUE + 17));
        state.started("a", 10, 20, 0); assertFalse(state.naturallyEnded("a", 200));
        state.started("a", 10, 20, 0); assertFalse(state.naturallyEnded("a", 29));
        state.started("a", 10, 20, 0); assertFalse(state.naturallyEnded("a", 0));
    }
    @Test void ServerWithUnboundedGroupIdsCannotGrowTheTrackerWithoutLimit() {
        var state = new CooldownReadyState();
        for (int i = 0; i < 1000; i++) state.started("g" + i, 0, 20, 0);
        assertEquals(256, state.size());
        assertFalse(state.naturallyEnded("g0", 20)); assertTrue(state.naturallyEnded("g999", 20));
    }
}
