package ru.bloodhelper.client.modules;

import java.util.Optional;
import ru.bloodhelper.client.config.QuickCommandsSettings;

/** Pure hit-testing and one-shot dispatch, also used by the interactive screen. */
public final class QuickCommandWheelState {
    public static final double INNER_RADIUS = 45;
    public static final double OUTER_RADIUS = 124;
    private final QuickCommandAction[] actions = new QuickCommandAction[4];
    private final String[] labels = new String[4];
    private boolean finished;

    public QuickCommandWheelState(QuickCommandsSettings settings) {
        for (int i = 0; i < 4; i++) {
            var slot = settings.slots != null && i < settings.slots.length ? settings.slots[i] : null;
            String value = slot == null ? "" : QuickCommandsSettings.clean(slot.value, 256);
            actions[i] = QuickCommandAction.parse(value).orElse(null);
            String label = slot == null ? "" : QuickCommandsSettings.clean(slot.label, 28);
            labels[i] = label.isEmpty() ? value : label;
        }
    }

    public String label(int index) { return labels[index]; }
    public QuickCommandAction action(int index) { return actions[index]; }
    public boolean finished() { return finished; }
    public void cancel() { finished = true; }

    public Optional<QuickCommandAction> select(int index) {
        if (finished || index < 0 || index >= actions.length || actions[index] == null) return Optional.empty();
        finished = true;
        return Optional.of(actions[index]);
    }

    /** Coordinates in the 256px design space: top, right, bottom, left. */
    public static int sector(double x, double y) {
        double squared = x * x + y * y;
        if (!Double.isFinite(squared) || squared < INNER_RADIUS * INNER_RADIUS
                || squared > OUTER_RADIUS * OUTER_RADIUS || Math.abs(Math.abs(x) - Math.abs(y)) < 3) return -1;
        if (Math.abs(y) > Math.abs(x)) return y < 0 ? 0 : 2;
        return x > 0 ? 1 : 3;
    }
}
