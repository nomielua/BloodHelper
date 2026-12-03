package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ZoomSettings;
import static org.junit.jupiter.api.Assertions.*;

class ZoomStateTest {
    @Test void inventoryReleaseIsContinuousAndFinishesAtConfiguredTime() {
        for (boolean toggle : new boolean[]{false, true}) {
            for (boolean scrolled : new boolean[]{false, true}) {
                var settings = new ZoomSettings(); settings.zoomOutSeconds = .4;
                var state = state(settings);
                state.input(true, true, 1, toggle); state.advance(0); state.advance(200_000_000L);
                if (scrolled) { state.scroll(3); state.advance(300_000_000L); }
                long now = scrolled ? 300_000_000L : 200_000_000L;
                float before = state.fov(90);
                state.suspend(true, toggle); state.advance(now);
                assertEquals(before, state.fov(90), "Opening inventory must not jump");
                assertFalse(state.zooming()); assertFalse(state.scroll(1));
                state.suspend(true, toggle); state.advance(now + 200_000_000L);
                assertTrue(state.fov(90) > before && state.fov(90) < 90);
                state.suspend(true, toggle); state.advance(now + 400_000_000L);
                assertEquals(90, state.fov(90));
                state.input(true, true, 0, toggle); state.advance(now + 500_000_000L);
                assertEquals(90, state.fov(90), "Closing inventory cannot resume a held zoom");
                state.input(true, false, 0, toggle);
                state.input(true, true, 1, toggle); state.advance(now + 600_000_000L);
                state.advance(now + 1_600_000_000L); assertTrue(state.fov(90) < 90);
            }
        }
    }

    @Test void holdTransitionsFinishAtTheConfiguredTimes() {
        var settings = new ZoomSettings();
        var state = state(settings);
        state.input(true, true, 1, false);
        state.advance(0); state.advance(500_000_000L);
        assertTrue(state.fov(90) < 90 && state.fov(90) > 36);
        state.advance(1_000_000_000L);
        assertEquals(36, state.fov(90));
        state.input(true, false, 0, false);
        state.advance(1_000_000_000L);
        assertEquals(36, state.fov(90), "Release has no first-frame jump");
        state.advance(1_250_000_000L);
        assertTrue(state.fov(90) > 36 && state.fov(90) < 90);
        state.advance(1_500_000_000L);
        assertEquals(90, state.fov(90)); assertEquals(1, state.sensitivity());
    }

    @Test void sameElapsedTimeProducesSameZoomAtDifferentFrameRates() {
        var slow = state(new ZoomSettings()); var fast = state(new ZoomSettings());
        slow.input(true, true, 1, false); fast.input(true, true, 1, false);
        slow.advance(0); fast.advance(0);
        for (int step = 1; step <= 4; step++) slow.advance(step * 40_000_000L);
        for (int step = 1; step <= 40; step++) fast.advance(step * 4_000_000L);
        assertEquals(slow.divisor(), fast.divisor(), 1e-12);
        assertEquals(slow.fov(110), fast.fov(110));
    }

    @Test void offOrUnavailablePreservesEveryIncomingFovExactly() {
        var state = instantState(new ZoomSettings());
        state.input(true, true, 1, false); state.advance(0);
        state.input(false, true, 0, false);
        for (float fov : new float[]{2, 7.5f, 19, 90, 190, -0f, Float.POSITIVE_INFINITY,
                Float.intBitsToFloat(0x7fc00123)})
            assertEquals(Float.floatToRawIntBits(fov), Float.floatToRawIntBits(state.fov(fov)));
        state.input(true, true, 0, false); state.advance(1);
        assertEquals(1, state.divisor(), "Returning from a menu cannot resume a held key");
        state.input(true, false, 0, false);
        state.input(true, true, 1, false); state.advance(2);
        assertEquals(2.5, state.divisor());
    }

    @Test void freshPressRecoversWhenAControlsScreenConsumedTheOldRelease() {
        var state = instantState(new ZoomSettings());
        state.input(false, true, 0, false);
        state.input(true, true, 1, false); state.advance(1);
        assertEquals(2.5, state.divisor());
    }

    @Test void toggleUsesTruePressesAndNeverHeldRepeats() {
        var settings = new ZoomSettings(); settings.toggle = true;
        var state = instantState(settings);
        state.input(true, true, 1, true); state.advance(0);
        assertEquals(2.5, state.divisor());
        state.input(true, true, 0, true); state.advance(1);
        state.input(true, false, 0, true); state.advance(2);
        assertEquals(2.5, state.divisor());
        state.input(true, true, 1, true); state.advance(3);
        assertEquals(1, state.divisor());
        state.input(true, false, 2, true); state.advance(4);
        assertEquals(1, state.divisor());
    }

    @Test void changingModeDuringAHoldDoesNotLatchIt() {
        var state = instantState(new ZoomSettings());
        state.input(true, true, 1, false); state.advance(0);
        state.input(true, true, 0, true); state.advance(1);
        assertEquals(1, state.divisor());
        state.input(true, false, 0, true);
        state.input(true, true, 1, true); state.advance(2);
        assertEquals(2.5, state.divisor());
    }

    @Test void scrollUsesGeometricTiersWithOneToOneHundredBounds() {
        var state = instantState(new ZoomSettings());
        assertFalse(state.scroll(1));
        state.input(true, true, 1, false); state.advance(0);
        assertTrue(state.scroll(1)); state.advance(1);
        assertEquals(3.75, state.divisor(), 1e-12); assertEquals(24, state.fov(90));
        assertTrue(state.scroll(32)); state.advance(2); assertEquals(100, state.divisor());
        assertTrue(state.scroll(32)); state.advance(3); assertEquals(100, state.divisor());
        assertTrue(state.scroll(-32)); state.advance(4); assertEquals(1, state.divisor());
        assertTrue(state.scroll(-32)); state.advance(5); assertEquals(1, state.divisor());
    }

    @Test void fractionalWheelInputIsAccumulatedAndInvalidDeltasPassThrough() {
        var state = instantState(new ZoomSettings());
        state.input(true, true, 1, false); state.advance(0);
        assertTrue(state.scroll(.5)); state.advance(1); assertEquals(2.5, state.divisor());
        assertTrue(state.scroll(.5)); state.advance(2); assertEquals(3.75, state.divisor(), 1e-12);
        assertFalse(state.scroll(Double.NaN)); assertFalse(state.scroll(Double.POSITIVE_INFINITY));
        assertFalse(state.scroll(0));
    }

    @Test void scrollOffAndReleaseImmediatelyReturnWheelOwnership() {
        var settings = new ZoomSettings(); var state = instantState(settings);
        state.input(true, true, 1, false); state.advance(0);
        settings.scrollEnabled = false; assertFalse(state.scroll(1));
        settings.scrollEnabled = true; state.input(true, false, 0, false);
        assertFalse(state.scroll(1), "Fade-out does not consume normal hotbar scrolling");
    }

    @Test void releaseResetAndOptionalRetentionDoNotJumpOrLeakAcrossSessions() {
        var settings = new ZoomSettings(); var state = instantState(settings);
        state.input(true, true, 1, false); state.advance(0);
        state.scroll(2); state.advance(1); assertEquals(5.625, state.divisor(), 1e-12);
        settings.zoomOutSeconds = .15;
        state.input(true, false, 0, false); state.advance(1);
        assertEquals(5.625, state.divisor(), 1e-12, "Resetting tiers does not jump on release");
        state.advance(200_000_001L); assertEquals(1, state.divisor());
        state.input(true, true, 1, false); state.advance(200_000_002L); assertEquals(2.5, state.divisor());
        settings.rememberZoom = true; settings.zoomOutSeconds = 0;
        state.scroll(1); state.advance(200_000_003L); assertEquals(3.75, state.divisor(), 1e-12);
        state.input(true, false, 0, false); state.advance(200_000_004L);
        state.input(true, true, 1, false); state.advance(200_000_005L); assertEquals(3.75, state.divisor(), 1e-12);
        state.reset(); state.input(true, true, 1, false); state.advance(200_000_006L);
        assertEquals(2.5, state.divisor(), "Disconnect/profile reset clears remembered tiers");
    }

    @Test void relativeSensitivityFollowsScrollAndFixedModeIsStillAvailable() {
        var settings = new ZoomSettings(); var state = instantState(settings);
        state.input(true, true, 1, false); state.advance(0);
        assertEquals(.4, state.sensitivity());
        state.scroll(1); state.advance(1); assertEquals(1 / 3.75, state.sensitivity());
        settings.relativeSensitivity = false; assertEquals(.35, state.sensitivity(), 1e-12);
        settings.sensitivity = 1; assertEquals(1, state.sensitivity());
    }

    @Test void zeroDurationsAreInstantAndNonMonotonicTimeCannotReverseZoom() {
        var settings = new ZoomSettings(); settings.zoomInSeconds = settings.zoomOutSeconds = 0;
        var state = instantState(settings);
        state.input(true, true, 1, false); state.advance(100); assertEquals(2.5, state.divisor());
        state.advance(90); assertEquals(2.5, state.divisor());
        state.input(true, false, 0, false); state.advance(101); assertEquals(1, state.divisor());
    }

    @Test void activeFovComposesAnotherModsVerySmallAngleWithoutClamping() {
        var state = instantState(new ZoomSettings()); state.input(true, true, 1, false); state.advance(0);
        assertEquals(.8f, state.fov(2)); assertEquals(3f, state.fov(7.5f));
    }

    @Test void initialOneHundredMagnificationIsHonoredWithoutAFovFloor() {
        var settings = new ZoomSettings(); settings.magnification = 100; settings.sanitize();
        var state = instantState(settings); state.input(true, true, 1, false); state.advance(0);
        assertEquals(100, state.divisor()); assertEquals(.7f, state.fov(70));
        assertEquals(.01, state.sensitivity());
        state.scroll(1000); state.advance(1); assertEquals(100, state.divisor());
        state.input(true, false, 0, false); state.advance(2); assertEquals(70, state.fov(70));
    }

    @Test void initialDefaultHasZoomifyExponentialEaseOutRatherThanSmoothstep() {
        var state = state(new ZoomSettings());
        state.input(true, true, 1, false); state.advance(0); state.advance(500_000_000L);
        // Halfway through a Zoomify exponential transition, almost all distance
        // is covered; the rest eases gently into the target instead of snapping.
        assertTrue(state.fov(90) > 36 && state.fov(90) < 39);
        state.advance(1_000_000_000L); assertEquals(36, state.fov(90));
    }

    @Test void wheelIsSmoothAndGeometricWithoutRestartingTheInitialTransition() {
        var settings = new ZoomSettings(); settings.zoomInSeconds = .2;
        var state = state(settings);
        state.input(true, true, 1, false); state.advance(0); state.advance(200_000_000L);
        assertEquals(2.5, state.divisor());
        state.scroll(1); state.advance(200_000_000L);
        assertEquals(2.5, state.divisor(), "Wheel edge must keep the visible FOV");
        state.advance(250_000_000L);
        assertEquals(2.5 * Math.pow(1.5, .3), state.divisor(), 1e-12);
        double firstFrame = state.divisor();
        state.scroll(1); state.advance(250_000_000L);
        assertEquals(firstFrame, state.divisor(), 1e-12, "Repeated wheel edges cannot jump");
        state.advance(300_000_000L);
        assertTrue(state.divisor() > firstFrame && state.divisor() < 5.625);
        state.scroll(-2); state.advance(300_000_000L);
        double beforeReverse = state.divisor();
        state.advance(350_000_000L);
        assertTrue(state.divisor() < beforeReverse && state.divisor() > 2.5);
    }

    @Test void scrollSmoothingIsFrameRateIndependentAndNeverOvershoots() {
        var slow = state(new ZoomSettings()); var fast = state(new ZoomSettings());
        for (var state : new ZoomState[]{slow, fast}) {
            state.input(true, true, 1, false); state.advance(0); state.advance(1_000_000_000L);
            state.scroll(32); state.advance(1_000_000_000L);
        }
        for (int frame = 1; frame <= 6; frame++) slow.advance(1_000_000_000L + frame * 50_000_000L);
        for (int frame = 1; frame <= 60; frame++) fast.advance(1_000_000_000L + frame * 5_000_000L);
        assertEquals(slow.divisor(), fast.divisor(), 1e-10);
        assertTrue(fast.divisor() > 2.5 && fast.divisor() < 100);
        slow.advance(10_000_000_000L); assertEquals(100, slow.divisor(), 1e-10);
    }

    @Test void repeatedFrameQueriesAndTinyFirstDeltaCannotSnapOrSpeedUpTheZoom() {
        var state = state(new ZoomSettings());
        state.input(true, true, 1, false); state.advance(0);
        assertEquals(90, state.fov(90));
        state.advance(1); assertTrue(Math.abs(90 - state.fov(90)) < .0001);
        state.advance(100_000_000L);
        double divisor = state.divisor();
        for (int query = 0; query < 100; query++) state.advance(100_000_000L);
        state.advance(99_000_000L);
        assertEquals(divisor, state.divisor());
    }

    @Test void rapidReleaseAndRepressDuringInitialAndScrollTransitionsAreContinuous() {
        var settings = new ZoomSettings();
        var state = state(settings);
        state.input(true, true, 1, false); state.advance(0); state.advance(80_000_000L);
        double partial = state.divisor();
        state.input(true, false, 0, false); state.advance(80_000_000L);
        assertEquals(partial, state.divisor(), 1e-12);
        state.advance(100_000_000L); assertTrue(state.divisor() < partial);
        double released = state.divisor();
        state.input(true, true, 1, false); state.advance(100_000_000L);
        assertEquals(released, state.divisor(), 1e-12);
        state.advance(180_000_000L); assertTrue(state.divisor() > released);
        state.scroll(32); state.advance(180_000_000L); state.advance(480_000_000L);
        double scrolled = state.divisor();
        state.input(true, false, 0, false); state.advance(480_000_000L);
        assertEquals(scrolled, state.divisor(), 1e-10);
        state.advance(510_000_000L);
        double onRelease = state.divisor();
        assertTrue(onRelease < scrolled);
        state.input(true, true, 1, false); state.advance(510_000_000L);
        assertEquals(onRelease, state.divisor(), 1e-10);
        state.advance(2_000_000_000L); assertEquals(2.5, state.divisor(), 1e-10);
    }

    private static ZoomState instantState(ZoomSettings settings) {
        settings.zoomInSeconds = settings.zoomOutSeconds = 0;
        return state(settings);
    }

    private static ZoomState state(ZoomSettings settings) {
        var state = new ZoomState(); state.configure(settings); return state;
    }
}
