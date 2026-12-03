package ru.bloodhelper.client.modules;

/** Session-only F3+B state, independent from the saved module switch. */
public final class HitboxVisibility {
    private boolean moduleEnabled, hidden;
    public boolean visible(boolean enabled) {
        if (moduleEnabled != enabled) { moduleEnabled = enabled; hidden = false; }
        return enabled && !hidden;
    }
    public boolean toggle(boolean enabled) {
        visible(enabled);
        if (enabled) hidden = !hidden;
        return enabled && !hidden;
    }
}
