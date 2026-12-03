package ru.bloodhelper.client.config;

/** Optional recording inside Death Recap, not an additional always-running HUD. */
public final class CombatTimelineSettings {
    public boolean enabled = false;
    public int windowSeconds = 20;
    public boolean showHealth = true;
    public boolean showEffects = true;
    public boolean showTotems = true;

    public void sanitize() { windowSeconds = Math.clamp(windowSeconds, 10, 60); }
}
