package ru.bloodhelper.client.hud;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class FrameHistoryTest {
    @Test void ringIsBoundedOrderedAndMeasuredInMilliseconds() {
        var history = new FrameHistory(3);
        history.frame(0, true);
        history.frame(10_000_000, true);
        history.frame(30_000_000, true);
        history.frame(60_000_000, true);
        history.frame(100_000_000, true);
        assertArrayEquals(new double[]{20, 30, 40}, history.samples());
        assertEquals(30, history.mean());
        var copy = history.samples(); copy[0] = 999;
        assertEquals(20, history.samples()[0]);
    }
    @Test void runningAverageMatchesVisibleWindowAfterManyWrapsAndReset() {
        var history = new FrameHistory(90);
        long time = 0;
        history.frame(time, true);
        for (int i = 1; i <= 10_000; i++) {
            time += 1_000_000L + (i * 7919L % 40_000_000L);
            history.frame(time, true);
            if (i % 127 == 0) {
                double expected = java.util.Arrays.stream(history.samples()).average().orElseThrow();
                assertEquals(expected, history.mean(), 1e-9);
            }
        }
        history.frame(time + 1, false);
        history.frame(time + 10_000_000, true);
        history.frame(time + 16_250_000, true);
        assertArrayEquals(new double[]{6.25}, history.samples());
        assertEquals(6.25, history.mean());
    }

    @Test void menusLongGapsAndClockReversalDoNotProduceFrameSpikes() {
        var history = new FrameHistory(90);
        history.frame(0, true); history.frame(8_000_000, true);
        history.frame(10_000_000, false);
        assertEquals(0, history.samples().length);
        assertTrue(Double.isNaN(history.mean()));
        history.frame(5_000_000_000L, true);
        assertEquals(0, history.samples().length);
        history.frame(5_010_000_000L, true);
        assertEquals(10, history.mean());
        history.frame(8_000_000_000L, true);
        assertEquals(0, history.samples().length);
        history.frame(1, true);
        assertEquals(0, history.samples().length);
    }
}
