package ru.bloodhelper.client.modules;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Only render/culling bounds; the entity's collision box is never modified. */
public final class HitboxRenderBounds {
    private HitboxRenderBounds() {}

    public static AABB interpolated(AABB box, Vec3 currentPosition, Vec3 renderPosition) {
        return box.move(renderPosition.subtract(currentPosition));
    }

    public static AABB culling(AABB box, Vec3 eye, Vec3 directionEnd) {
        // The look-direction line can be on screen while the body is outside the frustum.
        AABB visible = directionEnd == null ? box : box.minmax(new AABB(eye, directionEnd));
        return visible.inflate(.05); // Keep thin strokes on the edge of the view.
    }
}
