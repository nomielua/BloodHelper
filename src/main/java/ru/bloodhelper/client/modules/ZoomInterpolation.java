/*
 * Adapted from Zoomify Interpolator.kt and TransitionType.kt, copyright isXander.
 * Java port, 2026: continuous-time scroll smoothing and exact exponential endpoints.
 * SPDX-License-Identifier: LGPL-3.0-or-later
 * Source: isXander/Zoomify f5f923279401eac8bbb6b7ac406c869f7377c7b2.
 * See docs/licenses/zoomify-provenance.json and LICENSE_Zoomify_LGPL-3.0.txt.
 */
package ru.bloodhelper.client.modules;

/** Zoomify's independent timed initial transition and smoothed scroll interpolation. */
final class ZoomInterpolation {
    private ZoomInterpolation() {}

    static final class Transition {
        private double value, phase;
        private boolean goingIn = true;

        double value() { return value; }

        void set(double value) {
            this.value = Math.clamp(value, 0, 1);
            phase = inverse(this.value, goingIn);
        }

        void advance(double target, double seconds, double timeIn, double timeOut) {
            target = Math.clamp(target, 0, 1);
            if (target == value) return;
            boolean nextDirection = target > value;
            if (nextDirection != goingIn) {
                goingIn = nextDirection;
                // Zoomify TransitionInterpolator: reproject through the inverse
                // curve so an interrupted press/release keeps the visible value.
                phase = inverse(value, goingIn);
            }
            double duration = goingIn ? timeIn : timeOut;
            if (duration == 0) {
                set(target);
                return;
            }
            if (seconds <= 0) return;
            double targetPhase = inverse(target, goingIn);
            phase = goingIn ? Math.min(targetPhase, phase + seconds / duration)
                    : Math.max(targetPhase, phase - seconds / duration);
            value = phase == targetPhase ? target : apply(phase, goingIn);
        }
    }

    /** Upstream defaults use 70% smoothing: keep 70% of the error per 50 ms. */
    static double scroll(double current, double target, double seconds, boolean instant) {
        if (instant || Math.abs(target - current) <= 1e-8) return target;
        if (seconds <= 0) return current;
        // Exact continuous-time equivalent of SmoothInterpolator's 20 Hz step.
        // Unlike diff * rate * dt it cannot overshoot on a slow frame and gives
        // the same result at 30, 60, 144 and higher frame rates.
        double remaining = Math.pow(.70, seconds / .05);
        double value = target + (current - target) * remaining;
        return Math.abs(target - value) <= 1e-8 ? target : value;
    }

    private static double apply(double t, boolean goingIn) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        // Normalized EASE_OUT_EXP / its EASE_IN_EXP opposite from TransitionType.
        // Floating-point 1/1023 keeps endpoints continuous (no integer division).
        return goingIn ? -Math.expm1(-10 * Math.log(2) * t) * (1024.0 / 1023)
                : Math.expm1(10 * Math.log(2) * t) / 1023;
    }

    private static double inverse(double value, boolean goingIn) {
        if (value <= 0) return 0;
        if (value >= 1) return 1;
        return goingIn ? -Math.log1p(-value * (1023.0 / 1024)) / (10 * Math.log(2))
                : Math.log1p(value * 1023) / (10 * Math.log(2));
    }
}
