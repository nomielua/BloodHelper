package ru.bloodhelper.client.modules;

import java.util.LinkedHashMap;
import java.util.Map;

/** Events come from native cooldown hooks, never from a wall-clock estimate. */
public final class CooldownReadyState {
    private static final int LIMIT = 256;
    private record Cycle(int start, int duration) {}
    private final Map<String, Cycle> cycles = new LinkedHashMap<>();

    public void started(String group, int tick, int duration, int minimumTicks) {
        cycles.remove(group);
        if (group == null || duration <= 0 || duration < Math.max(0, minimumTicks)) return;
        if (cycles.size() >= LIMIT) cycles.remove(cycles.keySet().iterator().next());
        cycles.put(group, new Cycle(tick, duration));
    }

    /** Called only for onCooldownEnded during native tick(), never explicit removeCooldown. */
    public boolean naturallyEnded(String group, int tick) {
        Cycle cycle = cycles.remove(group);
        // Long subtraction deliberately rejects a wrap or manipulated tick counter. The vanilla
        // signed endTime comparison may end wrapped timers early: that is not an actual ready cue.
        return cycle != null && (long) tick - cycle.start == cycle.duration;
    }

    public void cancelled(String group) { cycles.remove(group); }
    public void reset() { cycles.clear(); }
    public int size() { return cycles.size(); }
}
