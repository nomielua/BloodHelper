package ru.bloodhelper.client.lyrics;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KineticLyricsLayoutTest {
    @Test void lookingUpDownOrSidewaysKeepsNewCueInFrontOfTheCamera() {
        for (double yaw : new double[] {0, 67, -132, 180}) {
            for (double pitch : new double[] {-89, -60, 0, 60, 89}) {
                var rotation = new Quaternionf().rotationYXZ((float) Math.toRadians(180 - yaw),
                        (float) Math.toRadians(-pitch), 0);
                var forward = new Vector3d(0, 0, -1).rotate(new org.joml.Quaterniond(rotation));
                var offset = KineticLyricsLayout.offset(rotation, 3, 0, 0);
                assertEquals(3, offset.length(), 1e-5);
                assertEquals(3, offset.dot(forward), 1e-5);
                assertEquals(-Math.sin(Math.toRadians(pitch)) * 3, offset.y, 1e-5,
                        "Pitch must affect the world-space spawn height");
            }
        }
    }

    @Test void spreadAndVerticalOffsetsFollowCameraRightAndUpInsteadOfWorldHorizontal() {
        var rotation = new Quaternionf().rotationYXZ(1.2f, -1.1f, 0);
        var right = new Vector3d(1, 0, 0).rotate(new org.joml.Quaterniond(rotation));
        var up = new Vector3d(0, 1, 0).rotate(new org.joml.Quaterniond(rotation));
        var forward = new Vector3d(0, 0, -1).rotate(new org.joml.Quaterniond(rotation));
        double angle = Math.toRadians(32.5);
        var offset = KineticLyricsLayout.offset(rotation, 3, angle, -.12);
        assertEquals(Math.sin(angle) * 3, offset.dot(right), 1e-5);
        assertEquals(Math.cos(angle) * 3, offset.dot(forward), 1e-5);
        assertEquals(-.12, offset.dot(up), 1e-5);
    }

    @Test void nearbyGroundMovesTextBeforeTheSurfaceAndScalesByTheSameRatio() {
        double fraction = KineticLyricsLayout.visibleFraction(3, 1);
        assertTrue(fraction > 0);
        assertEquals(.84, 3 * fraction, 1e-8);
        assertEquals(1, KineticLyricsLayout.visibleFraction(3, 4));
        assertTrue(KineticLyricsLayout.visibleFraction(3, 0) > 0);
    }
}
