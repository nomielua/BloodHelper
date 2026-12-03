package ru.bloodhelper.client.visuals;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.MotionBlurSettings;
import static org.junit.jupiter.api.Assertions.*;

class MotionBlurHistoryTest {
    private final MotionBlurHistory history = new MotionBlurHistory();
    private final Object world = new Object(), camera = new Object(), perspective = new Object(), settings = new Object();
    private double frame(long time, Object w, Object c, Object p, Object s, int width, int height, double x) {
        return history.advance(time, w, c, p, s, width, height, x, 1, 1, .45, 90);
    }
    private double frame(long time) { return frame(time, world, camera, perspective, settings, 1280, 720, 1); }
    @Test void firstFrameAndExplicitResetNeverSampleOldPixels() {
        assertEquals(0, frame(1_000_000)); assertTrue(frame(17_000_000) > 0);
        history.reset(); assertFalse(history.valid()); assertEquals(0, frame(33_000_000));
    }
    @Test void decayIsIndependentOfFrameRateAt30_60_144And240Fps() {
        double target = MotionBlurHistory.weight(1000, .45, 90);
        for (int fps : new int[]{30, 60, 144, 240})
            assertEquals(target, Math.pow(MotionBlurHistory.weight(1000.0 / fps, .45, 90), fps), 1e-20);
    }
    @Test void stallsAndNonMonotonicTimestampsSeedAgain() {
        frame(1_000_000); assertEquals(0, frame(400_000_000));
        assertEquals(0, frame(400_000_000)); assertEquals(0, frame(390_000_000));
        assertTrue(frame(406_000_000) > 0);
    }
    @Test void worldCameraPerspectiveSettingsAndResolutionChangesInvalidateHistory() {
        frame(1_000_000);
        assertEquals(0, frame(17_000_000, new Object(), camera, perspective, settings, 1280, 720, 1));
        assertEquals(0, frame(33_000_000));
        assertEquals(0, frame(49_000_000, world, new Object(), perspective, settings, 1280, 720, 1));
        frame(65_000_000);
        assertEquals(0, frame(81_000_000, world, camera, new Object(), settings, 1280, 720, 1));
        frame(97_000_000);
        assertEquals(0, frame(113_000_000, world, camera, perspective, new Object(), 1280, 720, 1));
        frame(129_000_000);
        assertEquals(0, frame(145_000_000, world, camera, perspective, settings, 1920, 1080, 1));
    }
    @Test void teleportClearsHistoryButNormalMovementDoesNot() {
        frame(1_000_000);
        assertTrue(frame(17_000_000, world, camera, perspective, settings, 1280, 720, 2) > 0);
        assertEquals(0, frame(33_000_000, world, camera, perspective, settings, 1280, 720, 40));
        assertTrue(frame(49_000_000, world, camera, perspective, settings, 1280, 720, 40) > 0);
    }
    @Test void invalidInputsCannotContaminateTemporalWeight() {
        assertEquals(0, MotionBlurHistory.weight(16, 0, 90));
        assertEquals(0, MotionBlurHistory.weight(16, Double.NaN, 90));
        assertEquals(0, MotionBlurHistory.weight(Double.POSITIVE_INFINITY, .45, 90));
        assertEquals(0, frame(1_000_000, world, camera, perspective, settings, 1280, 720, Double.NaN));
        assertFalse(history.valid()); assertEquals(0, frame(17_000_000));
    }
    @Test void strengthOrDurationChangesSeedCleanly() {
        frame(1_000_000);
        assertEquals(0, history.advance(17_000_000, world, camera, perspective, settings, 1280, 720, 1, 1, 1, .8, 90));
        assertEquals(0, history.advance(33_000_000, world, camera, perspective, settings, 1280, 720, 1, 1, 1, .8, 140));
    }
    @Test void settingsAreOptInAndSanitizeMalformedProfiles() {
        var s = new MotionBlurSettings(); assertFalse(s.enabled); assertTrue(s.duringZoom);
        s.strength = Double.NaN; s.durationMs = Double.POSITIVE_INFINITY; s.normalize();
        assertEquals(.45, s.strength); assertEquals(90, s.durationMs);
        s.strength = 12; s.durationMs = -50; s.normalize();
        assertEquals(.9, s.strength); assertEquals(20, s.durationMs);
    }
}
