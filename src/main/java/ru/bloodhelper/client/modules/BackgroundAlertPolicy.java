package ru.bloodhelper.client.modules;

import java.util.EnumMap;
import ru.bloodhelper.client.config.BackgroundAlertsSettings;

/** Pure event gate: foreground events are consumed, never replayed after Alt-Tab. */
final class BackgroundAlertPolicy {
    enum Event { MENTION, COMBAT, DISCONNECT }
    private final EnumMap<Event, Long> last = new EnumMap<>(Event.class);
    private boolean sampledCombat, previousCombat;

    boolean combatStarted(boolean active) {
        boolean result = sampledCombat && !previousCombat && active;
        sampledCombat = true;
        previousCombat = active;
        return result;
    }

    boolean acquire(Event event, BackgroundAlertsSettings settings, boolean focused, long now) {
        if (!settings.enabled || focused || !selected(event, settings)) return false;
        Long previous = last.get(event);
        long cooldown = Math.clamp(settings.cooldownSeconds, 3, 60) * 1000L;
        if (previous != null && now - previous < cooldown) return false;
        last.put(event, now);
        return true;
    }

    private static boolean selected(Event event, BackgroundAlertsSettings settings) {
        return switch (event) {
            case MENTION -> settings.mentions;
            case COMBAT -> settings.combat;
            case DISCONNECT -> settings.disconnect;
        };
    }

    void reset() {
        last.clear();
        sampledCombat = previousCombat = false;
    }
}
