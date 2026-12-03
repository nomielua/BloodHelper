package ru.bloodhelper.client.modules;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bounded observations of one life. No damage attribution or guesses about an effect removal. */
public final class CombatTimelineRecorder {
    public static final int MAX_EVENTS = 100;
    private static final int MAX_EFFECTS = 256;
    public enum Kind { HEALTH_LOSS, HEALTH_GAIN, ABSORPTION_LOSS, ABSORPTION_GAIN,
        EFFECT_GAIN, EFFECT_LOSS, EFFECT_LEVEL, TOTEM, DEATH }
    public record EffectState(String key, int level, int ticks, boolean infinite) {}
    public record Event(long beforeDeathMillis, Kind kind, float before, float after,
                        String effectKey, int beforeLevel, int afterLevel, boolean observedExpiry) {}
    private record TimedEvent(long at, Kind kind, float before, float after,
                              String effectKey, int beforeLevel, int afterLevel, boolean observedExpiry) {}
    private final ArrayDeque<TimedEvent> events = new ArrayDeque<>();
    private final Map<String, EffectState> effects = new LinkedHashMap<>();
    private final Map<String, EffectState> nextEffects = new LinkedHashMap<>();
    private long windowMillis, lastAt;
    private float health, absorption;
    private boolean active, effectsInitialized, healthEnabled, effectsEnabled, totemsEnabled;
    private Object lastTotemNotification;
    private List<Event> frozen;

    public void begin(long now, float health, float absorption, int seconds,
                      boolean healthEnabled, boolean effectsEnabled, boolean totemsEnabled) {
        reset();
        this.windowMillis = Math.clamp(seconds, 10, 60) * 1_000L;
        this.lastAt = now;
        this.health = safe(health);
        this.absorption = safe(absorption);
        this.healthEnabled = healthEnabled;
        this.effectsEnabled = effectsEnabled;
        this.totemsEnabled = totemsEnabled;
        active = true;
    }

    public void health(long now, float currentHealth, float currentAbsorption) {
        if (!active) return;
        now = advance(now);
        if (Float.isFinite(currentHealth)) {
            currentHealth = safe(currentHealth);
            if (healthEnabled && Math.abs(currentHealth - health) > .001f)
                add(now, currentHealth < health ? Kind.HEALTH_LOSS : Kind.HEALTH_GAIN,
                        health, currentHealth, "", 0, 0, false);
            health = currentHealth;
        }
        if (Float.isFinite(currentAbsorption)) {
            currentAbsorption = safe(currentAbsorption);
            if (healthEnabled && Math.abs(currentAbsorption - absorption) > .001f)
                add(now, currentAbsorption < absorption ? Kind.ABSORPTION_LOSS : Kind.ABSORPTION_GAIN,
                        absorption, currentAbsorption, "", 0, 0, false);
            absorption = currentAbsorption;
        }
    }

    /** A server removal is always reported as unknown; it can also be milk, a command or expiry. */
    public void effects(long now, Iterable<EffectState> observed, boolean serverRemoval) {
        if (!active || !effectsEnabled) return;
        now = advance(now);
        nextEffects.clear();
        for (EffectState effect : observed) {
            if (effect == null || effect.key() == null || effect.key().isBlank()
                    || effect.key().length() > 256 || nextEffects.size() >= MAX_EFFECTS) continue;
            nextEffects.put(effect.key(), effect);
        }
        if (effectsInitialized) {
            for (EffectState effect : nextEffects.values()) {
                EffectState old = effects.get(effect.key());
                if (old == null) add(now, Kind.EFFECT_GAIN, 0, 0, effect.key(), 0, effect.level(), false);
                else if (old.level() != effect.level())
                    add(now, Kind.EFFECT_LEVEL, 0, 0, effect.key(), old.level(), effect.level(), false);
                // Timer countdowns and same-level refreshes deliberately do not flood the history.
            }
            for (EffectState old : effects.values()) if (!nextEffects.containsKey(old.key()))
                add(now, Kind.EFFECT_LOSS, 0, 0, old.key(), old.level(), 0,
                        !serverRemoval && !old.infinite() && old.ticks() <= 1);
        }
        effects.clear();
        effects.putAll(nextEffects);
        effectsInitialized = true;
    }

    /** Each actual status packet has one identity; repeated processing of that packet is harmless. */
    public void totem(long now, Object notification) {
        if (!active || !totemsEnabled || notification == null || notification == lastTotemNotification) return;
        lastTotemNotification = notification;
        add(advance(now), Kind.TOTEM, 0, 0, "", 0, 0, false);
    }

    public List<Event> freeze(long now) {
        if (frozen != null) return frozen;
        if (!active) return List.of();
        now = advance(now);
        add(now, Kind.DEATH, 0, 0, "", 0, 0, false);
        List<Event> result = new ArrayList<>(events.size());
        for (TimedEvent event : events) result.add(new Event(Math.max(0, now - event.at()), event.kind(),
                event.before(), event.after(), event.effectKey(), event.beforeLevel(), event.afterLevel(), event.observedExpiry()));
        frozen = List.copyOf(result);
        active = false;
        events.clear(); effects.clear(); nextEffects.clear(); lastTotemNotification = null;
        return frozen;
    }

    public void reset() {
        events.clear(); effects.clear(); nextEffects.clear(); frozen = null;
        active = false; effectsInitialized = false; lastTotemNotification = null;
    }
    public boolean active() { return active; }
    public int retainedEvents() { return events.size(); }

    private long advance(long now) {
        lastAt = Math.max(lastAt, now);
        while (!events.isEmpty() && lastAt - events.peekFirst().at() > windowMillis) events.removeFirst();
        return lastAt;
    }
    private void add(long now, Kind kind, float before, float after, String key, int oldLevel, int newLevel, boolean expiry) {
        while (events.size() >= MAX_EVENTS) events.removeFirst();
        events.addLast(new TimedEvent(now, kind, before, after, key, oldLevel, newLevel, expiry));
    }
    private static float safe(float value) { return Float.isFinite(value) ? Math.max(0, value) : 0; }
}
