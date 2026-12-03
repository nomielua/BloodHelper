package ru.bloodhelper.client.config;

/** A local camera effect; Minecraft's stored FOV and mouse options stay untouched. */
public final class ZoomSettings {
    public boolean enabled = false;
    public double magnification = 2.5;
    public double sensitivity = 0.35;
    public boolean toggle = false;
    public boolean relativeSensitivity = true;
    public boolean affectHandFov = true;
    public boolean relativeViewBobbing = true;
    public boolean scrollEnabled = true;
    public double scrollStep = 1.5;
    public boolean rememberZoom = false;
    public double zoomInSeconds = 1.0;
    public double zoomOutSeconds = 0.5;
    private int defaultsVersion;

    public void sanitize() {
        if (defaultsVersion == 0 && hasLegacyDefaults()) {
            magnification = 2.5;
            zoomInSeconds = 1.0;
            zoomOutSeconds = 0.5;
        }
        defaultsVersion = 1;
        magnification = Double.isFinite(magnification) ? Math.clamp(magnification, 2.0, 100.0) : 2.5;
        sensitivity = Double.isFinite(sensitivity) ? Math.clamp(sensitivity, 0.05, 1.0) : 0.35;
        scrollStep = Double.isFinite(scrollStep) ? Math.clamp(scrollStep, 1.05, 2.0) : 1.5;
        zoomInSeconds = Double.isFinite(zoomInSeconds) ? Math.clamp(zoomInSeconds, 0.0, 1.0) : 1.0;
        zoomOutSeconds = Double.isFinite(zoomOutSeconds) ? Math.clamp(zoomOutSeconds, 0.0, 1.0) : 0.5;
    }

    private boolean hasLegacyDefaults() {
        // Old JSON did not record whether 4x was explicitly chosen. Only migrate
        // the complete old default combination; preserve every distinct setup.
        return magnification == 4 && sensitivity == .35 && !toggle && relativeSensitivity
                && affectHandFov && relativeViewBobbing && scrollEnabled && scrollStep == 1.5
                && !rememberZoom && zoomInSeconds == .20 && zoomOutSeconds == .15;
    }
}
