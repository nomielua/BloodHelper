package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.WaypointSettings;
import static org.junit.jupiter.api.Assertions.*;

class WaypointMathTest {
    @Test void serverIdentityIsStableButKeepsDifferentPortsAndLocalWorldsApart() {
        assertEquals(WaypointMath.remoteScope("play.example.org"), WaypointMath.remoteScope(" PLAY.EXAMPLE.ORG:25565 "));
        assertEquals(WaypointMath.remoteScope("play.example.org"), WaypointMath.remoteScope("play.example.org.:25565"));
        assertNotEquals(WaypointMath.remoteScope("play.example.org"), WaypointMath.remoteScope("play.example.org:25566"));
        assertNotEquals(WaypointMath.remoteScope("play.example.org"), WaypointMath.remoteScope("other.example.org"));
        assertNotEquals(WaypointMath.scope("local", "saves/world-a"), WaypointMath.scope("local", "saves/world-b"));
        assertNotEquals(WaypointMath.scope("local", "same"), WaypointMath.scope("remote", "same"));
        assertEquals("", WaypointMath.remoteScope(null));
        assertEquals("", WaypointMath.remoteScope(" "));
        assertFalse(WaypointMath.remoteScope("play.example.org").contains("example"));
    }

    @Test void visibilityRequiresBothMatchingScopeAndMatchingDimension() {
        var entry = new WaypointSettings.Entry(); entry.scope = WaypointMath.remoteScope("one.test");
        assertTrue(WaypointMath.matches(entry, entry.scope, "minecraft:overworld"));
        assertFalse(WaypointMath.matches(entry, WaypointMath.remoteScope("two.test"), "minecraft:overworld"));
        assertFalse(WaypointMath.matches(entry, entry.scope, "minecraft:the_nether"));
        assertFalse(WaypointMath.matches(entry, "", "minecraft:overworld"));
        assertFalse(WaypointMath.matches(entry, null, null));
    }

    @Test void bearingUsesMinecraftYawAndWrapsAcrossNorth() {
        assertEquals(0, WaypointMath.bearing(0, 0, 0, 0, 100), .00001);
        assertEquals(90, WaypointMath.bearing(0, 0, 0, -100, 0), .00001);
        assertEquals(-90, WaypointMath.bearing(0, 0, 0, 100, 0), .00001);
        assertEquals(-180, WaypointMath.bearing(0, 0, 0, 0, -100), .00001);
        assertEquals(0, WaypointMath.bearing(0, 0, 90, -100, 0), .00001);
        assertEquals(1, WaypointMath.bearing(0, 0, 179, 0, -100), .00001);
        assertEquals(-1, WaypointMath.bearing(0, 0, -179, 0, -100), .00001);
        assertEquals(0, WaypointMath.bearing(0, 0, 12, 0, 0), .00001);
    }

    @Test void distanceIncludesElevationAndLargeCoordinatesWithoutIntegerOverflow() {
        var entry = new WaypointSettings.Entry(); entry.x = 3; entry.y = 4; entry.z = 0;
        assertEquals(5, WaypointMath.distance(.5, 0, .5, entry), .00001);
        entry.x = 30_000_000; entry.z = 30_000_000;
        assertTrue(Double.isFinite(WaypointMath.distance(-30_000_000, 64, -30_000_000, entry)));
    }
}
