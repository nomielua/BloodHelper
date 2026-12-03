package ru.bloodhelper.client.hud;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small monotonic display transitions. Never changes the underlying game values. */
public final class HudMotion {
    private final Map<String, Value> values = new LinkedHashMap<>();

    public double value(String key, double target, long now, boolean enabled, double milliseconds) {
        if (values.size() >= 256 && !values.containsKey(key)) values.remove(values.keySet().iterator().next());
        return values.computeIfAbsent(key, ignored -> new Value()).to(target, now, enabled, milliseconds);
    }

    public void reset() { values.clear(); }

    public static final class Value {
        private double current;
        private long previous;
        private boolean initialized;

        public double to(double target, long now, boolean enabled, double milliseconds) {
            if (!Double.isFinite(target)) target = 0;
            long elapsed = now - previous;
            // Reopening a screen, a suspended client and reconnects start at the real value.
            if (!initialized || !enabled || milliseconds <= 0 || elapsed < 0 || elapsed > 500_000_000L) {
                current = target;
                initialized = true;
            } else if (elapsed > 0) {
                double amount = -Math.expm1(-elapsed / (milliseconds * 250_000.));
                current += (target - current) * Math.clamp(amount, 0, 1);
                if (Math.abs(target - current) < .001) current = target;
            }
            previous = now;
            return current;
        }

        public void reset() { initialized = false; previous = 0; }
    }
}
