package ru.bloodhelper.client.modules;

import net.minecraft.world.scores.Team;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LunarNameVisibilityTest {
    @Test void extendedRangeNeverExtendsSneakingOrAcceptsInvalidCoordinates() {
        assertTrue(LunarNameVisibility.inRange(63 * 63, false, false));
        assertFalse(LunarNameVisibility.inRange(64 * 64, false, false));
        assertTrue(LunarNameVisibility.inRange(140 * 140, false, true));
        assertFalse(LunarNameVisibility.inRange(32 * 32, true, true));
        assertTrue(LunarNameVisibility.inRange(31 * 31, true, true));
        assertFalse(LunarNameVisibility.inRange(Double.NaN, false, true));
        assertFalse(LunarNameVisibility.inRange(Double.POSITIVE_INFINITY, false, true));
    }
    @Test void explicitServerHidingAlwaysWins() {
        assertFalse(LunarNameVisibility.teamAllows(Team.Visibility.NEVER, true, true, true, true));
        assertFalse(LunarNameVisibility.teamAllows(Team.Visibility.ALWAYS, false, false, false, false));
    }
    @Test void teamVisibilityRetainsVanillaFriendlyInvisibleAndTeamlessSemantics() {
        assertTrue(LunarNameVisibility.teamAllows(Team.Visibility.HIDE_FOR_OTHER_TEAMS, false, false, true, false));
        assertFalse(LunarNameVisibility.teamAllows(Team.Visibility.HIDE_FOR_OTHER_TEAMS, true, false, true, true));
        assertTrue(LunarNameVisibility.teamAllows(Team.Visibility.HIDE_FOR_OTHER_TEAMS, true, true, false, true));
        assertFalse(LunarNameVisibility.teamAllows(Team.Visibility.HIDE_FOR_OWN_TEAM, true, true, true, true));
        assertTrue(LunarNameVisibility.teamAllows(Team.Visibility.HIDE_FOR_OWN_TEAM, true, false, true, false));
    }
}
