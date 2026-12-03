package ru.bloodhelper.client.modules;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OpponentCooldownStateTest {
    private static final long EPOCH = 1_791_750_000_000L;
    private static final long NOW = 5_000_000_000L;
    private static final long SECOND = 1_000_000_000L;
    private static final OpponentCooldownState.PlayerKey PLAYER = player(1);

    @Test void retainedAbilitiesContinueAfterSwitchAndExpireIndependently() {
        var state = state();
        observe(state, "mace", "boost", 10, "boost");
        observe(state, "mace", "secondary", 20, "secondary");
        observe(state, "katana", "teleport", 5, "teleport");
        assertEquals(3, state.snapshot(PLAYER, NOW).size());
        // Only another weapon is now held: there are no mace observations, but its two timers continue.
        state.retainPlayers(Set.of(PLAYER));
        var later = state.snapshot(PLAYER, NOW + 6 * SECOND);
        assertEquals(2, later.size());
        assertEquals("boost", later.get(0).value());
        assertEquals(4, later.get(0).seconds());
        assertEquals(14, later.get(1).seconds());
        assertTrue(state.snapshot(PLAYER, NOW + 20 * SECOND).isEmpty());
    }

    @Test void unchangedStampCannotExtendOrResurrectCooldownWhenWallClockMovesBack() {
        var state = state();
        observe(state, "mace", "boost", 10, "boost");
        long stamp = EPOCH / 50 + 200;
        state.observe(PLAYER, "mace", "boost", stamp, EPOCH - 60_000, NOW + 4 * SECOND, "same");
        assertEquals(6, state.snapshot(PLAYER, NOW + 4 * SECOND).getFirst().seconds());
        state.observe(PLAYER, "mace", "boost", stamp, EPOCH - 60_000, NOW + 11 * SECOND, "same");
        assertTrue(state.snapshot(PLAYER, NOW + 11 * SECOND).isEmpty());
    }

    @Test void newHigherDeadlineRefreshesOnlyItsOwnAbilityAndStalePacketsDoNotReplaceIt() {
        var state = state();
        observe(state, "mace", "boost", 10, "old");
        observe(state, "mace", "secondary", 30, "secondary");
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 400, EPOCH + 5_000, NOW + 5 * SECOND, "new");
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 200, EPOCH + 6_000, NOW + 6 * SECOND, "stale");
        var entries = state.snapshot(PLAYER, NOW + 6 * SECOND);
        assertEquals("new", entries.get(0).value());
        assertEquals(14, entries.get(0).seconds());
        assertEquals(24, entries.get(1).seconds());
    }

    @Test void sameAbilityOnSeparateItemInstancesIsNotMerged() {
        var state = state();
        observe(state, "uuid:a", "boost", 10, "first copy");
        observe(state, "uuid:b", "boost", 20, "second copy");
        assertEquals(2, state.snapshot(PLAYER, NOW).size());
    }

    @Test void rejectsMalformedNegativeOverflowAndOutOfRangeTimes() {
        var state = state();
        for (long stamp : new long[] {-1, 0, Long.MAX_VALUE, EPOCH / 50 - 1,
                EPOCH / 50 + OpponentCooldownState.MAX_DURATION_TICKS + 1})
            state.observe(PLAYER, "mace", "boost", stamp, EPOCH, NOW, "bad");
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 200, -1, NOW, "bad");
        state.observe(PLAYER, "", "boost", EPOCH / 50 + 200, EPOCH, NOW, "bad");
        state.observe(PLAYER, "mace", "x".repeat(161), EPOCH / 50 + 200, EPOCH, NOW, "bad");
        assertTrue(state.snapshot(PLAYER, NOW).isEmpty());
        assertEquals(0, state.playerCount());
    }

    @Test void remainingTimeRoundsUpAndNanoTimeWrapDoesNotExtendIt() {
        var state = state();
        long start = Long.MAX_VALUE - SECOND;
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 60, EPOCH, start, "ok");
        assertEquals(3, state.snapshot(PLAYER, start + SECOND / 2).getFirst().seconds());
        assertEquals(1, state.snapshot(PLAYER, start + 2 * SECOND + 1).getFirst().seconds());
        assertTrue(state.snapshot(PLAYER, start + 3 * SECOND).isEmpty());
    }

    @Test void departureDeathDisableAndWorldReplacementClearOldTimers() {
        var state = state();
        observe(state, "mace", "boost", 10, "old world");
        state.retainPlayers(Set.of());
        assertTrue(state.snapshot(PLAYER, NOW).isEmpty());
        observe(state, "mace", "boost", 10, "old body");
        state.clear();
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 200, EPOCH, NOW, "disabled");
        assertTrue(state.snapshot(PLAYER, NOW).isEmpty());
        state.world(new Object());
        observe(state, "mace", "boost", 10, "old server");
        state.world(new Object());
        assertTrue(state.snapshot(PLAYER, NOW).isEmpty());
        assertEquals(0, state.playerCount());
    }

    @Test void newEntityIdOrReusedIdCannotInheritEarlierPlayerTimers() {
        var state = state();
        observe(state, "mace", "boost", 10, "old body");
        var respawn = new OpponentCooldownState.PlayerKey(PLAYER.uuid(), 400);
        state.observe(respawn, "katana", "teleport", EPOCH / 50 + 100, EPOCH, NOW, "new body");
        assertTrue(state.snapshot(PLAYER, NOW).isEmpty());
        var other = new OpponentCooldownState.PlayerKey(UUID.randomUUID(), 400);
        state.observe(other, "katana", "teleport", EPOCH / 50 + 100, EPOCH, NOW, "other player");
        assertTrue(state.snapshot(respawn, NOW).isEmpty());
        assertEquals(1, state.playerCount());
        state.forgetPlayer(other); // Same UUID/id but a different client-side entity instance.
        assertTrue(state.snapshot(other, NOW).isEmpty());
    }

    @Test void payloadAndPublishedListAreDefensiveCopies() {
        var state = new OpponentCooldownState<StringBuilder>(value -> new StringBuilder(value.toString()));
        state.world(new Object());
        var original = new StringBuilder("icon");
        state.observe(PLAYER, "mace", "boost", EPOCH / 50 + 200, EPOCH, NOW, original);
        original.append(" changed");
        var snapshot = state.snapshot(PLAYER, NOW);
        assertEquals("icon", snapshot.getFirst().value().toString());
        snapshot.getFirst().value().append(" changed again");
        assertEquals("icon", state.snapshot(PLAYER, NOW).getFirst().value().toString());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
    }

    @Test void cacheHasHardPlayerAndAbilityLimits() {
        var state = state();
        for (int i = 0; i < OpponentCooldownState.MAX_PLAYERS + 10; i++) {
            for (int ability = 0; ability < OpponentCooldownState.MAX_ABILITIES_PER_PLAYER + 10; ability++)
                state.observe(player(i), "item", "ability" + ability, EPOCH / 50 + 200, EPOCH, NOW, "icon");
            assertTrue(state.abilityCount(player(i)) <= OpponentCooldownState.MAX_ABILITIES_PER_PLAYER);
        }
        assertEquals(OpponentCooldownState.MAX_PLAYERS, state.playerCount());
        assertTrue(state.snapshot(player(0), NOW).isEmpty());
    }

    private static OpponentCooldownState<String> state() {
        var state = new OpponentCooldownState<String>(value -> value);
        state.world(new Object());
        return state;
    }
    private static void observe(OpponentCooldownState<String> state, String item, String ability, int seconds, String value) {
        state.observe(PLAYER, item, ability, EPOCH / 50 + seconds * 20L, EPOCH, NOW, value);
    }
    private static OpponentCooldownState.PlayerKey player(int n) { return new OpponentCooldownState.PlayerKey(new UUID(0, n), n); }
}
