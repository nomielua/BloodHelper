package ru.bloodhelper.client.modules;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HitboxRenderBoundsTest {
    @Test void movingEntityIsCulledWhereItIsActuallyDrawn() {
        var collision = new AABB(4.7, 10, -.3, 5.3, 11.8, .3);
        var rendered = HitboxRenderBounds.interpolated(collision, new Vec3(5, 10, 0), new Vec3(3, 10, 0));
        assertEquals(2.7, rendered.minX, 1e-6); assertEquals(3.3, rendered.maxX, 1e-6);
        assertEquals(4.7, collision.minX, 1e-6); assertEquals(5.3, collision.maxX, 1e-6);
    }
    @Test void directionLineKeepsItsVisiblePartWhenBodyLeavesTheScreen() {
        var box = new AABB(5.7, 0, -.3, 6.3, 1.8, .3);
        var cull = HitboxRenderBounds.culling(box, new Vec3(6, 1.6, 0), new Vec3(2, 1.6, 0));
        assertTrue(cull.intersects(new AABB(1, 0, -1, 3, 2, 1)));
        assertFalse(box.intersects(new AABB(1, 0, -1, 3, 2, 1)));
    }
    @Test void disabledDirectionDoesNotExtendCullingTowardAnInvisibleArrow() {
        var box = new AABB(5.7, 0, -.3, 6.3, 1.8, .3);
        var cull = HitboxRenderBounds.culling(box, Vec3.ZERO, null);
        assertFalse(cull.intersects(new AABB(1, 0, -1, 3, 2, 1)));
        assertEquals(.05, box.minX - cull.minX, 1e-6);
    }
    @Test void scaledAndCrouchingDimensionsStayExactInTheDrawnBox() {
        var small = new AABB(-.15, 0, -.15, .15, .75, .15);
        var rendered = HitboxRenderBounds.interpolated(small, Vec3.ZERO, new Vec3(7, 4, 9));
        assertEquals(.3, rendered.getXsize(), 1e-6); assertEquals(.75, rendered.getYsize(), 1e-6);
        assertEquals(4, rendered.minY, 1e-6);
    }
}
