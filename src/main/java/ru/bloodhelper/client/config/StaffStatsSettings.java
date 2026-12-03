package ru.bloodhelper.client.config;

public final class StaffStatsSettings extends ClientConfig.WidgetSettings {
    public boolean showBans = true;
    public boolean showMutes = true;
    public boolean showVoiceMutes = true;
    public boolean showReports = true;
    public StaffStatsSettings() { position = new ClientConfig.HudPosition(.02, .47); }
}
