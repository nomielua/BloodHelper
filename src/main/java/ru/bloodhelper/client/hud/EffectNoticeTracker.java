package ru.bloodhelper.client.hud;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Observes received local effect transitions; warmup/disabled baselines never create grant notices. */
final class EffectNoticeTracker {
    enum Change { NONE, GRANTED, REFRESHED }
    private record Observed(int ticks, int amplifier, boolean infinite) {}
    private final Map<String, Observed> effects = new HashMap<>();

    Change observe(String id, int ticks, int amplifier, boolean infinite, boolean baseline) {
        Observed previous = effects.put(id, new Observed(ticks, amplifier, infinite));
        if (baseline) return Change.NONE;
        if (previous == null) return Change.GRANTED;
        if (amplifier != previous.amplifier || infinite != previous.infinite) return Change.REFRESHED;
        // Ignore ordinary ticking and small packet corrections. A real reapplication must
        // add at least two seconds; this also avoids one-tick refresh spam from server effects.
        return !infinite && (long)ticks - previous.ticks >= 40 ? Change.REFRESHED : Change.NONE;
    }

    void retain(Set<String> present) { effects.keySet().retainAll(present); }
    void clear() { effects.clear(); }

    static String body(Change change, int ticks, boolean infinite, String language) {
        boolean ru = "ru".equals(language);
        String time = infinite ? (ru ? "без ограничения" : "indefinitely")
                : (ru ? "на " : "for ") + Math.max(1L, ((long)ticks + 19) / 20) + (ru ? "с" : "s");
        return (change == Change.REFRESHED ? (ru ? "обновлено " : "refreshed ")
                : (ru ? "выдано " : "granted ")) + time;
    }
}
