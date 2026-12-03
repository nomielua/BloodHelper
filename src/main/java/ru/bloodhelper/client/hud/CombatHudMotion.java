package ru.bloodhelper.client.hud;

import java.util.LinkedHashMap;
import java.util.Map;

/** One short interpolation only when switching layouts. Editor manipulation stays immediate. */
public final class CombatHudMotion {
    private static final long DURATION = 240_000_000L;
    private final Map<String, State> states = new LinkedHashMap<>();
    private static final class State {
        boolean combat, moving;
        long started;
        double fromX, fromY, fromScale;
        HudLayout.Placement last;
    }
    public void reset() { states.clear(); }
    public HudLayout.Placement place(String key, HudLayout.Placement target, int width, int height,
                                     int screenWidth, int screenHeight, boolean combat, boolean editing,
                                     boolean animate, long now) {
        State state = states.get(key);
        if (state == null) {
            state = new State(); state.combat = combat; state.last = target;
            if (states.size() >= 272) states.remove(states.keySet().iterator().next());
            states.put(key, state);
        }
        if (state.combat != combat) {
            state.combat = combat; state.started = now; state.moving = true;
            state.fromX = state.last.x(); state.fromY = state.last.y(); state.fromScale = state.last.scale();
        }
        double progress = Math.clamp((now - state.started) / (double) DURATION, 0, 1);
        if (editing || !animate || progress >= 1) state.moving = false;
        if (!state.moving) return state.last = target;
        double blend = 1 - Math.pow(1 - progress, 3);
        double scale = state.fromScale + (target.scale() - state.fromScale) * blend;
        scale = Math.min(scale, Math.min(Math.max(1, screenWidth - 4) / (double)Math.max(1, width),
                Math.max(1, screenHeight - 4) / (double)Math.max(1, height)));
        int w = (int) Math.ceil(width * scale), h = (int) Math.ceil(height * scale);
        int x = (int) Math.round(state.fromX + (target.x() - state.fromX) * blend);
        int y = (int) Math.round(state.fromY + (target.y() - state.fromY) * blend);
        return state.last = new HudLayout.Placement(Math.clamp(x, 0, Math.max(0, screenWidth - w)),
                Math.clamp(y, 0, Math.max(0, screenHeight - h)), w, h, scale);
    }
}
