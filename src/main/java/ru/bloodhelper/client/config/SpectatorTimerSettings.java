package ru.bloodhelper.client.config;

public final class SpectatorTimerSettings extends ClientConfig.WidgetSettings {
    public boolean continueAcrossModes = true;
    public boolean onlyWhileSpectating = false;
    public SpectatorTimerSettings() { position = new ClientConfig.HudPosition(.02, .36); }
}
