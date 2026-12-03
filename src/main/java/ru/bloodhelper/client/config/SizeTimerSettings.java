package ru.bloodhelper.client.config;

/** Local-player display only; durations are estimates configured for the current server. */
public final class SizeTimerSettings extends ClientConfig.WidgetSettings {
    public int enlargedSeconds = 30;
    public int reducedSeconds = 25;
    public boolean showProgress = true;

    public SizeTimerSettings() {
        position = new ClientConfig.HudPosition(.02, .26);
    }
    public void sanitize() {
        enlargedSeconds = Math.clamp(enlargedSeconds, 1, 120);
        reducedSeconds = Math.clamp(reducedSeconds, 1, 120);
    }
}
