package ru.bloodhelper.client.modules;

/** One outstanding attack; damage confirmation never credits unrelated attacks. Times are monotonic. */
public final class CombatMetrics {
    private int pending = -1, target = -1, combo;
    private long attemptedAt, lastHit;
    private double pendingReach, reach = Double.NaN;
    public void attack(int entity, double distance, long now) {
        if (!Double.isFinite(distance) || distance < 0 || distance > 64) return;
        pending = entity; pendingReach = distance; attemptedAt = now;
    }
    public void confirmed(int victim, boolean localAttacker, long now, long timeout) {
        if (!localAttacker || victim != pending || now - attemptedAt < 0 || now - attemptedAt > 800_000_000L) return;
        combo = victim == target && now - lastHit <= timeout ? Math.min(999, combo + 1) : 1;
        target = victim; reach = pendingReach; lastHit = now; pending = -1;
    }
    public int combo(long now, long timeout) { return now - lastHit <= timeout ? combo : 0; }
    public double reach(long now, long timeout) { return now - lastHit <= timeout ? reach : Double.NaN; }
    public void reset() { pending = target = -1; combo = 0; lastHit = attemptedAt = 0; reach = Double.NaN; }
}
