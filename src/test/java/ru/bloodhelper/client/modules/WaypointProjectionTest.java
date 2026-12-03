package ru.bloodhelper.client.modules;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WaypointProjectionTest {
    private final Matrix4f projection = new Matrix4f().perspective((float)Math.toRadians(90), 2, .05f, 1000);
    @Test void targetInFrontAndCameraRotationProjectToScreen() {
        var p = WaypointProjection.project(projection, 0, 0, -10, 800, 400);
        assertNotNull(p); assertEquals(400, p.x(), .001); assertEquals(200, p.y(), .001);
        var right = WaypointProjection.project(projection, 5, 0, -10, 800, 400);
        assertTrue(right.x() > p.x());
        var rotated = new Matrix4f(projection).rotateY((float)Math.PI / 2);
        var rotatedPoint = WaypointProjection.project(rotated, 10, 0, 0, 800, 400);
        assertNotNull(rotatedPoint); assertEquals(400, rotatedPoint.x(), .01);
    }
    @Test void behindCameraNearPlaneAndOffscreenDoNotCreateMirroredMarkers() {
        assertNull(WaypointProjection.project(projection, 0, 0, 10, 800, 400));
        assertNull(WaypointProjection.project(projection, 0, 0, -.001, 800, 400));
        assertNull(WaypointProjection.project(projection, 1000, 0, -1, 800, 400));
        assertNull(WaypointProjection.project(projection, Double.NaN, 0, -1, 800, 400));
    }
}
