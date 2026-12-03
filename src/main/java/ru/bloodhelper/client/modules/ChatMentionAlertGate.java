package ru.bloodhelper.client.modules;

/** Monotonic, constant-memory throttle; highlighting is deliberately independent of this gate. */
public final class ChatMentionAlertGate {
    private boolean alerted;
    private long lastAt;
    public boolean acquire(long nowMillis, int cooldownSeconds) {
        long elapsed = nowMillis - lastAt;
        if (alerted && elapsed >= 0 && elapsed < Math.clamp(cooldownSeconds, 1, 30) * 1000L) return false;
        alerted = true;
        lastAt = nowMillis;
        return true;
    }
    public void clear() { alerted = false; lastAt = 0; }
}
