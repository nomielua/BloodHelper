package ru.bloodhelper.client.hud;

/** One short signal for a burst of alerts, even when they originate in different modules. */
public final class AlertSoundGate {
    private long lastAt = Long.MIN_VALUE;
    public boolean acquire(long now) {
        if (lastAt != Long.MIN_VALUE && now >= lastAt && now - lastAt < 800) return false;
        lastAt = now;
        return true;
    }
    public void clear() { lastAt = Long.MIN_VALUE; }
}
