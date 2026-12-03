package ru.bloodhelper.client.config;

/** Desktop notifications are opt-in and independent of their in-game counterparts. */
public final class BackgroundAlertsSettings {
    public boolean enabled = false;
    public boolean mentions = true;
    public boolean combat = true;
    public boolean disconnect = true;
    public boolean sound = false;
    public int cooldownSeconds = 10;

    public void sanitize() { cooldownSeconds = Math.clamp(cooldownSeconds, 3, 60); }
}
