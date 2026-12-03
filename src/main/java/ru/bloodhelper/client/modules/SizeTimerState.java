package ru.bloodhelper.client.modules;

/** Tracks one observed scale. No entity collection, guessed start after login, or wall-clock jumps. */
public final class SizeTimerState {
    public enum Size { NORMAL, ENLARGED, REDUCED }
    public record Snapshot(Size size, double seconds, float remaining, boolean estimated, boolean overdue) {}
    private boolean observed, timed;
    private Size size = Size.NORMAL;
    private long startedTick, lastTick;
    private int durationTicks;

    public void observe(double scale, long tick, int enlargedSeconds, int reducedSeconds) {
        if (!Double.isFinite(scale) || scale <= 0 || (observed && tick < lastTick)) reset();
        if (!Double.isFinite(scale) || scale <= 0) return;
        Size next = scale > 1.15 ? Size.ENLARGED : scale < .85 ? Size.REDUCED : Size.NORMAL;
        if (!observed || next != size) {
            timed = observed && next != Size.NORMAL;
            startedTick = tick;
            durationTicks = Math.clamp(next == Size.ENLARGED ? enlargedSeconds : reducedSeconds, 1, 120) * 20;
            size = next;
        }
        observed = true;
        lastTick = tick;
    }
    public Snapshot snapshot() {
        if (!observed || size == Size.NORMAL) return null;
        long remaining = durationTicks - Math.max(0, lastTick - startedTick);
        boolean overdue = timed && remaining <= 0;
        return new Snapshot(size, timed && !overdue ? remaining / 20.0 : Double.NaN,
                timed ? (float)Math.clamp(remaining / (double)durationTicks, 0, 1) : 0, timed, overdue);
    }
    public void reset() { observed = timed = false; size = Size.NORMAL; startedTick = lastTick = 0; durationTicks = 0; }
}
