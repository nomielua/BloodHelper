package ru.bloodhelper.client.modules;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LunarNamePlacementTest {
    @Test void loweredClientAttachmentCannotPutTheNameInsideStandingCrouchingOrSwimmingPlayers() {
        for (double height : new double[]{1.8, 1.5, .6})
            assertEquals(height + .5, LunarNamePlacement.anchorHeight(height - .4, height), 1e-6);
    }

    @Test void higherCustomAttachmentsKeepTheirHeight() {
        assertEquals(3, LunarNamePlacement.anchorHeight(2.5, 1.8), 1e-6);
    }

    @Test void enlargedTextAndBackgroundRemainAboveTheSameAnchorAtDifferentCameraAngles() {
        Vec3 anchor = new Vec3(3, 2.3, 8);
        for (float pitch : new float[]{-80, -30, 0, 30, 80}) {
            var rotation = new Quaternionf().rotationYXZ(.7f, (float)Math.toRadians(pitch), 0);
            var inverse = new Quaternionf(rotation).conjugate();
            for (float scale : new float[]{.025f, .1f, .5f, 2f}) {
                var pose = LunarNamePlacement.pose(anchor, rotation, scale, 9);
                for (float bottom : new float[]{8, 9, 10}) {
                    var point = pose.transformPosition(new Vector3f(0, bottom, 0));
                    var fromAnchor = point.sub((float)anchor.x, (float)anchor.y, (float)anchor.z).rotate(inverse);
                    assertTrue(fromAnchor.y >= -1e-5, "glyph/background below the anchor, pitch=" + pitch + " scale=" + scale);
                }
                var bottom = pose.transformPosition(new Vector3f(0, 10, 0));
                assertEquals(anchor.x, bottom.x, 1e-5);
                assertEquals(anchor.y, bottom.y, 1e-5);
                assertEquals(anchor.z, bottom.z, 1e-5);
            }
        }
    }

    @Test void scoreRowStaysBelowTheNameAndAboveTheHead() {
        var rotation = new Quaternionf();
        var pose = LunarNamePlacement.pose(new Vec3(0, 2.3, 0), rotation, .2f, 9);
        var scoreBottom = pose.transformPosition(new Vector3f(0, 9, 0));
        var nameBottom = pose.translate(0, -9 * 1.15f, 0).transformPosition(new Vector3f(0, 9, 0));
        assertTrue(scoreBottom.y > 2.3);
        assertTrue(nameBottom.y > scoreBottom.y);
    }
}
