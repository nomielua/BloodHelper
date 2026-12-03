/*
 * Zoomify-derived zoom interpolation and geometric scroll tiers, copyright isXander.
 * Adapted for BLOODHELPER, 2026: Java state machine, bounded 1..100x zoom,
 * separate exponential initial/scroll interpolation and input/focus cancellation.
 * SPDX-License-Identifier: LGPL-3.0-or-later
 * Source: isXander/Zoomify f5f923279401eac8bbb6b7ac406c869f7377c7b2 (2.15.2+1.21.11).
 * See docs/licenses/zoomify-provenance.json and LICENSE_Zoomify_LGPL-3.0.txt.
 */
package ru.bloodhelper.client.modules;

import ru.bloodhelper.client.config.ZoomSettings;

/** Frame-time zoom with no dependency on Minecraft or its stored camera options. */
final class ZoomState {
    private static final double MAX_MAGNIFICATION = 100.0;
    private ZoomSettings settings = new ZoomSettings();
    private final ZoomInterpolation.Transition initial = new ZoomInterpolation.Transition();
    private double ratio = 1, initialEndpoint = 1, initialTarget;
    private double scrollInterpolation, scrollTarget;
    private double wheelRemainder;
    private int scrollTiers;
    private boolean target, activeTarget, toggled, toggleMode, blockedUntilRelease;
    private long lastNanos = Long.MIN_VALUE;

    void configure(ZoomSettings settings) { this.settings = settings; }

    void input(boolean available, boolean keyDown, int presses, boolean newToggleMode) {
        if (!available) {
            cancel();
            blockedUntilRelease = keyDown;
            toggleMode = newToggleMode;
            return;
        }
        if (toggleMode != newToggleMode) {
            toggled = false;
            blockedUntilRelease = keyDown && presses == 0;
            toggleMode = newToggleMode;
        }
        if (blockedUntilRelease) {
            // A fresh PRESS also proves the old hold ended, even if a Controls
            // key-capture screen consumed its release before our observer ran.
            if (!keyDown || presses > 0) blockedUntilRelease = false;
            else { target = false; return; }
        }
        if (toggleMode && (presses & 1) != 0) toggled = !toggled;
        boolean nextTarget = toggleMode ? toggled : keyDown;
        if (!nextTarget && target) {
            wheelRemainder = 0;
            if (!settings.rememberZoom) scrollTiers = 0;
        }
        target = nextTarget;
    }

    /** Opening a GUI releases the zoom without destroying its current interpolation. */
    void suspend(boolean keyDown, boolean newToggleMode) {
        if (target && !settings.rememberZoom) scrollTiers = 0;
        target = toggled = false;
        wheelRemainder = 0;
        blockedUntilRelease = keyDown;
        toggleMode = newToggleMode;
    }

    void advance(long nowNanos) {
        double seconds = lastNanos == Long.MIN_VALUE || nowNanos <= lastNanos ? 0
                : (nowNanos - lastNanos) / 1_000_000_000.0;
        if (lastNanos == Long.MIN_VALUE || nowNanos > lastNanos) lastNanos = nowNanos;
        // Account for the time before an input event using the old target.
        // Retargeting at this timestamp never borrows an entire previous frame.
        advanceCurrent(seconds);
        if (activeTarget != target) {
            double baseRatio = 1 / initialMagnification();
            // Fold the current geometric scroll into the initial transition on
            // release/reversal, like ZoomHelper.reset(), without a visible jump
            // when it happens before the initial transition has finished.
            initialEndpoint = Math.min(baseRatio, ratio);
            initial.set((1 - ratio) / (1 - initialEndpoint));
            initialTarget = target ? (1 - baseRatio) / (1 - initialEndpoint) : 0;
            scrollInterpolation = 0;
            activeTarget = target;
        }
        // Smoothing happens in geometric tier space, independently of the
        // initial transition. Turning the wheel never restarts zoom-in easing.
        scrollTarget = target ? Math.log(requestedMagnification() / initialMagnification())
                / Math.log(scrollStep()) : 0;
        advanceCurrent(0);
    }

    private void advanceCurrent(double seconds) {
        double timeIn = clamp(settings.zoomInSeconds, 0, 1, 1);
        double timeOut = clamp(settings.zoomOutSeconds, 0, 1, .5);
        initial.advance(initialTarget, seconds, timeIn, timeOut);
        scrollInterpolation = ZoomInterpolation.scroll(scrollInterpolation, scrollTarget, seconds, timeIn == 0);
        double progress = initial.value();
        double baseRatio = progress == 0 ? 1 : progress == 1 ? initialEndpoint
                : 1 + (initialEndpoint - 1) * progress;
        ratio = Math.clamp(baseRatio / Math.pow(scrollStep(), scrollInterpolation), 1 / MAX_MAGNIFICATION, 1);
    }

    boolean scroll(double delta) {
        if (!target || !settings.scrollEnabled || !Double.isFinite(delta) || delta == 0) return false;
        wheelRemainder += Math.clamp(delta, -32, 32);
        int steps = (int)wheelRemainder;
        if (steps != 0) {
            wheelRemainder -= steps;
            double base = initialMagnification();
            double step = scrollStep();
            int minimum = -(int)Math.ceil(Math.log(base) / Math.log(step));
            int maximum = (int)Math.ceil(Math.log(MAX_MAGNIFICATION / base) / Math.log(step));
            scrollTiers = Math.clamp(scrollTiers + steps, minimum, maximum);
        }
        // Sub-notch and limit-bound turns must not change the hotbar selection.
        return true;
    }

    double requestedMagnification() {
        // Zoomify ZoomHelper: initial divisor multiplied by a geometric scroll tier.
        return Math.clamp(initialMagnification() * Math.pow(scrollStep(), scrollTiers), 1, MAX_MAGNIFICATION);
    }

    private double initialMagnification() { return clamp(settings.magnification, 2, MAX_MAGNIFICATION, 2.5); }
    private double scrollStep() { return clamp(settings.scrollStep, 1.05, 2, 1.5); }

    float fov(float original) {
        // Preserve another camera mod's incoming value exactly when idle. Never
        // clamp it to Minecraft's settings range, even during our active zoom.
        return ratio == 1 ? original : (float)(original * ratio);
    }

    double sensitivity() {
        if (ratio == 1) return 1;
        if (settings.relativeSensitivity) return ratio;
        double engaged = Math.clamp((1 - ratio) / (1 - 1 / initialMagnification()), 0, 1);
        return 1 + (clamp(settings.sensitivity, .05, 1, .35) - 1) * engaged;
    }

    boolean zooming() { return target; }
    double divisor() { return 1 / ratio; }
    double amount() { return 1 - ratio; }

    private void cancel() {
        ratio = initialEndpoint = 1;
        initial.set(0);
        initialTarget = scrollInterpolation = scrollTarget = wheelRemainder = 0;
        target = activeTarget = toggled = false;
        if (!settings.rememberZoom) scrollTiers = 0;
        lastNanos = Long.MIN_VALUE;
    }

    void reset() {
        cancel();
        scrollTiers = 0;
        blockedUntilRelease = false;
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
}
