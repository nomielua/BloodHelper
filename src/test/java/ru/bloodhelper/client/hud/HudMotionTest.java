package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudMotionTest {
    @Test void displayTransitionDoesNotDependOnFrameRateOrOvershoot() {
        var slow = new HudMotion.Value();
        var fast = new HudMotion.Value();
        slow.to(0, 0, true, 140); fast.to(0, 0, true, 140);
        double a = slow.to(1, 100_000_000L, true, 140), b = 0;
        for (int i = 1; i <= 10; i++) b = fast.to(1, i * 10_000_000L, true, 140);
        assertEquals(a, b, .00001);
        assertTrue(a > 0 && a < 1);
        double down = fast.to(0, 120_000_000L, true, 140);
        assertTrue(down >= 0 && down < b);
    }
    @Test void DisabledAndSuspendedAnimationsUseTheRealValueImmediately() {
        var motion = new HudMotion.Value();
        assertEquals(3, motion.to(3, 0, true, 140));
        assertEquals(1, motion.to(1, 10_000_000L, false, 140));
        assertEquals(9, motion.to(9, 1_000_000_000L, true, 140));
        motion.reset();
        assertEquals(7, motion.to(7, 1_010_000_000L, true, 140));
    }
}
