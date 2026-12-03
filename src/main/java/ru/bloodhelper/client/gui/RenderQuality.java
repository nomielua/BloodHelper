package ru.bloodhelper.client.gui;

import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.RenderQualitySettings;

/** Shared presentation preferences. Text atlas resolution is intentionally unaffected. */
public final class RenderQuality {
    private static final RenderQualitySettings DEFAULTS = new RenderQualitySettings();
    private RenderQuality() { }
    public static RenderQualitySettings settings() {
        var config = BloodHelperClient.config();
        return config == null || config.renderQuality == null ? DEFAULTS : config.renderQuality;
    }
    public static boolean shadows() { return settings().shadows; }
    public static boolean diagnostics() { return settings().diagnostics; }
    public static double animationMillis(double normalMillis) { return settings().animationMillis(normalMillis); }
}
