package ru.bloodhelper.client.modules;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionfc;

/** Anchor the bottom of the lowest text row above the player's current pose. */
public final class LunarNamePlacement {
    private LunarNamePlacement() {}

    public static double anchorHeight(double attachmentHeight, double bodyHeight) {
        // Lunar may move the name attachment down into the model. Keep taller custom anchors.
        return Math.max(attachmentHeight, bodyHeight) + .5;
    }

    public static Matrix4f pose(Vec3 anchor, Quaternionfc cameraRotation, float scale, int lineHeight) {
        return new Matrix4f().translation((float)anchor.x, (float)anchor.y, (float)anchor.z)
                .rotate(cameraRotation).scale(scale, -scale, scale)
                // Font coordinates extend downwards. Lift in billboard space after scaling:
                // larger names grow upwards, including when the camera looks up or down.
                .translate(0, -(lineHeight + 1), 0);
    }
}
