package ru.bloodhelper.client.config;

import java.util.LinkedHashSet;
import java.util.Set;

/** Stable player-inventory positions, never the slot numbers of a server menu. */
public final class SlotLockSettings {
    public boolean enabled = false;
    /** The hint is independent of transaction protection and can be hidden without unlocking slots. */
    public boolean showHint = true;
    public Set<Integer> slots = new LinkedHashSet<>();
    public static boolean valid(int slot) { return slot >= 0 && slot <= 40; }
    public boolean locked(int slot) { return enabled && valid(slot) && slots != null && slots.contains(slot); }
    public void toggle(int slot) {
        if (!valid(slot)) return;
        if (slots == null) slots = new LinkedHashSet<>();
        if (!slots.remove(slot)) slots.add(slot);
    }
    public void sanitize() {
        var safe = new LinkedHashSet<Integer>();
        if (slots != null) for (Integer slot : slots) if (slot != null && valid(slot)) safe.add(slot);
        slots = safe;
    }
}
