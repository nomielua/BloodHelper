package ru.bloodhelper.client.config;
public final class CpsSettings extends ClientConfig.WidgetSettings {
    public String style = "BLOODHELPER";
    public boolean left = true, right = true, middle = false;
    public int windowSeconds = 1;
    public CpsSettings() { position = new ClientConfig.HudPosition(.02, .82); }
}
