package ru.bloodhelper.client.config;

/** Chat is inspected only on receipt and only while this module is enabled. */
public final class ChatMentionsSettings {
    public boolean enabled = false;
    public boolean highlight = true;
    public boolean notification = true;
    public boolean sound = true;
    public double soundVolume = 0.12;
    public int cooldownSeconds = 3;

    public void sanitize() {
        soundVolume = Double.isFinite(soundVolume) ? Math.clamp(soundVolume, 0.0, 0.5) : 0.12;
        cooldownSeconds = Math.clamp(cooldownSeconds, 1, 30);
    }
}
