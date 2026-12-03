package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatStateClockTest {
    @Test void serverZeroPacketAtShortIndicatorExpiryCannotEndCombatAtFifteenSeconds() {
        var clock = new CombatStateClock();
        clock.sample(100, 100, 400, true);
        clock.sample(399, 100, 400, true);
        clock.removed(400);
        assertTrue(clock.active()); assertEquals(15, clock.secondsRemaining());
        clock.removed(400); // Repeated zero packets must not restart or clear the window.
        clock.advance(500); assertEquals(10, clock.secondsRemaining());
        clock.advance(700); assertFalse(clock.active());
    }

    @Test void zeroPacketBeforeClientTickAndAfterLocalExpiryKeepTheOriginalDeadline() {
        var before = new CombatStateClock();
        before.sample(100, 100, 400, true);
        before.removed(399); assertEquals(15.05, before.secondsRemaining());
        before.advance(700); assertFalse(before.active());
        var after = new CombatStateClock();
        after.sample(100, 100, 400, true);
        after.advance(405); after.removed(405); assertEquals(14.75, after.secondsRemaining());
        after.removed(700); assertFalse(after.active());
    }

    @Test void earlierCancellationCustomTimersAndResetStillEndImmediately() {
        var clock = new CombatStateClock();
        clock.sample(100, 100, 400, true);
        clock.removed(250); assertFalse(clock.active());
        clock.sample(100, 100, 400, false);
        clock.removed(399); assertFalse(clock.active());
        clock.sample(100, 100, 700, true);
        clock.removed(400); assertFalse(clock.active());
        clock.sample(100, 100, 400, true);
        clock.removed(99); assertFalse(clock.active());
        clock.sample(100, 100, 400, true);
        clock.clear(); clock.removed(400); assertFalse(clock.active());
    }

    @Test void refreshedCombatUsesTheLatestIndicatorAndNeverTheOldExpiry() {
        var clock = new CombatStateClock();
        clock.sample(100, 100, 400, true);
        clock.removed(400); assertEquals(15, clock.secondsRemaining());
        clock.sample(450, 450, 750, true);
        clock.removed(750); assertEquals(15, clock.secondsRemaining());
        clock.advance(1049); assertEquals(.05, clock.secondsRemaining());
        clock.advance(1050); assertFalse(clock.active());
    }

    @Test void legacyFifteenSecondIndicatorRunsThirtySecondsWithoutChangingNativeCooldown() {
        var clock = new CombatStateClock();
        clock.sample(100, 100, 400, true);
        assertEquals(30, clock.secondsRemaining());
        clock.sample(200, 100, 400, true);
        assertEquals(25, clock.secondsRemaining());
        clock.advance(400); // The native 300-tick indicator has disappeared.
        assertTrue(clock.active()); assertEquals(15, clock.secondsRemaining());
        assertEquals(.5f, clock.remainingFraction());
        clock.advance(699); assertEquals(.05, clock.secondsRemaining());
        clock.advance(700); assertFalse(clock.active());
        clock.advance(701); assertFalse(clock.active());
    }

    @Test void shortIndicatorRefreshAndMidCycleEnableUseTheOriginalServerStart() {
        var clock = new CombatStateClock();
        clock.sample(200, 100, 400, true);
        assertEquals(25, clock.secondsRemaining());
        clock.advance(450);
        clock.sample(450, 450, 750, true);
        assertEquals(30, clock.secondsRemaining());
        clock.advance(750); assertEquals(15, clock.secondsRemaining());
        clock.advance(1049); assertTrue(clock.active());
        clock.advance(1050); assertFalse(clock.active());
    }

    @Test void correctionIsOnlyForLegacyPvpAndCanBeCancelledOrReset() {
        var clock = new CombatStateClock();
        clock.sample(100, 100, 400, false);
        assertEquals(15, clock.secondsRemaining()); // Custom groups keep their server duration.
        clock.sample(100, 100, 500, true); assertEquals(20, clock.secondsRemaining());
        clock.sample(100, 100, 700, true); assertEquals(30, clock.secondsRemaining());
        clock.sample(100, 100, 1300, true); assertEquals(60, clock.secondsRemaining());
        clock.sample(100, 100, 400, true); clock.clear(); clock.advance(200);
        assertFalse(clock.active());
        clock.sample(100, 100, 400, true); clock.advance(99);
        assertFalse(clock.active()); // Replaced/rewound native manager cannot prolong old combat.
    }

    @Test void bloodstoneCombatLastsThirtySecondsAndDoesNotEndAtFifteen() {
        assertEquals(30, CombatStateModule.BLOODSTONE_PVP_SECONDS);
        assertEquals(600, CombatStateModule.BLOODSTONE_PVP_TICKS);
        var clock = new CombatStateClock();
        clock.sample(100, 100, 700);
        assertTrue(clock.active()); assertEquals(30, clock.secondsRemaining());
        clock.sample(400, 100, 700);
        assertTrue(clock.active()); assertEquals(15, clock.secondsRemaining());
        assertEquals(.5f, clock.remainingFraction());
        clock.sample(699, 100, 700); assertTrue(clock.active());
        assertEquals(.05, clock.secondsRemaining());
        clock.sample(700, 100, 700); assertFalse(clock.active());
    }

    @Test void refreshUsesTheNewServerExpiryInsteadOfTheOldCycle() {
        var clock = new CombatStateClock(); clock.sample(500, 0, 600);
        assertEquals(5, clock.secondsRemaining());
        clock.sample(500, 500, 1100);
        assertEquals(30, clock.secondsRemaining()); assertEquals(1f, clock.remainingFraction());
        clock.sample(600, 500, 1100);
        assertTrue(clock.active()); assertEquals(25, clock.secondsRemaining());
    }

    @Test void enablingMidCycleUsesRemainingTicksRatherThanRestartingThirtySeconds() {
        var clock = new CombatStateClock(); clock.sample(475, 100, 700);
        assertEquals(11.25, clock.secondsRemaining());
        assertEquals(.375f, clock.remainingFraction());
    }

    @Test void serverTimingIsAuthoritativeEvenForAnExplicitShorterOrLongerGroup() {
        var clock = new CombatStateClock(); clock.sample(10, 10, 90);
        assertEquals(4, clock.secondsRemaining());
        clock.sample(10, 10, 1210); assertEquals(60, clock.secondsRemaining());
        clock.clear(); assertFalse(clock.active());
        assertEquals(0, clock.secondsRemaining()); assertEquals(0f, clock.remainingFraction());
    }

    @Test void expiredFutureStartAndWrappedNativeIntervalsCannotBecomeCombat() {
        var clock = new CombatStateClock();
        clock.sample(1000, 0, 600); assertFalse(clock.active());
        clock.sample(100, 101, 701); assertFalse(clock.active());
        clock.sample(100, 100, 100); assertFalse(clock.active());
        clock.sample(Integer.MAX_VALUE - 5, Integer.MAX_VALUE - 5, Integer.MIN_VALUE + 594);
        assertFalse(clock.active());
        clock.sample(Integer.MIN_VALUE + 10, Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertFalse(clock.active());
    }
}
