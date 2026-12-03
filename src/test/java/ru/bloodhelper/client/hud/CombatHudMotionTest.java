package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatHudMotionTest {
    private final CombatHudMotion motion = new CombatHudMotion();
    private final HudLayout.Placement normal = new HudLayout.Placement(10, 20, 100, 40, 1);
    private final HudLayout.Placement combat = new HudLayout.Placement(200, 100, 150, 60, 1.5);
    private HudLayout.Placement step(HudLayout.Placement target, boolean active, boolean editing, boolean animate, long now) {
        return motion.place("music", target, 100, 40, 640, 400, active, editing, animate, now);
    }
    @Test void switchingAnimatesFromRenderedPositionAndEndsAtExactTarget() {
        assertEquals(normal, step(normal, false, false, true, 0));
        assertEquals(normal, step(combat, true, false, true, 100_000_000));
        var middle = step(combat, true, false, true, 220_000_000);
        assertTrue(middle.x() > normal.x() && middle.x() < combat.x());
        assertTrue(middle.scale() > 1 && middle.scale() < 1.5);
        assertEquals((int)Math.ceil(100 * middle.scale()), middle.width());
        assertEquals((int)Math.ceil(40 * middle.scale()), middle.height());
        assertEquals(combat, step(combat, true, false, true, 340_000_000));
        assertEquals(combat, step(normal, false, false, true, 400_000_000));
        assertEquals(normal, step(normal, false, false, true, 640_000_000));
    }
    @Test void draggingAndDisabledAnimationNeverLagBehindCursor() {
        step(normal, false, false, true, 0);
        assertEquals(combat, step(combat, true, true, true, 100_000_000));
        assertEquals(normal, step(normal, false, false, false, 110_000_000));
        var dragged = new HudLayout.Placement(40, 60, 100, 40, 1);
        assertEquals(dragged, step(dragged, false, true, true, 111_000_000));
    }
    @Test void quickReversalStartsAtCurrentPositionAndResetDropsOtherProfileState() {
        step(normal, false, false, true, 0);
        step(combat, true, false, true, 100_000_000);
        var middle = step(combat, true, false, true, 170_000_000);
        var reversed = step(normal, false, false, true, 170_000_000);
        assertEquals(middle, reversed);
        assertEquals(normal, step(normal, false, false, true, 410_000_000));
        motion.reset();
        assertEquals(combat, step(combat, true, false, true, 420_000_000));
    }
    @Test void shrinkingViewportKeepsInterpolatedBoundsAndControlsInsideIt() {
        step(normal, false, false, true, 0);
        var target = HudLayout.place(90, 60, 100, 40, 2, 1, 1, "RIGHT", true);
        var p = motion.place("music", target, 100, 40, 90, 60, true, false, true, 100_000_000);
        assertTrue(p.x() >= 0 && p.y() >= 0);
        // A viewport resize invalidates the prior scale just like HudLayout's target scale.
        assertTrue(p.width() <= 90 && p.height() <= 60);
    }
}
