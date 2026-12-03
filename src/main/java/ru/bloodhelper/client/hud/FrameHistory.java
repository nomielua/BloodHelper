package ru.bloodhelper.client.hud;

/** A bounded, monotonic frame interval history; suspended rendering never becomes a spike. */
final class FrameHistory {
    private final double[] values;
    private int cursor, size;
    private double sum;
    private long previous = -1;
    FrameHistory(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity");
        values = new double[capacity];
    }
    void frame(long now, boolean active) {
        if (!active) { reset(); return; }
        if (previous >= 0) {
            long elapsed = now - previous;
            if (elapsed <= 0 || elapsed > 1_000_000_000L) { reset(); }
            else {
                if (size == values.length) sum -= values[cursor];
                values[cursor] = elapsed / 1_000_000.0;
                sum += values[cursor];
                cursor = (cursor + 1) % values.length;
                size = Math.min(size + 1, values.length);
            }
        }
        previous = now;
    }
    // Samples outside [cursor-size,cursor) are never exposed. Clearing the backing array
    // on every disabled/menu frame just creates memory traffic without changing the result.
    void reset() { cursor = size = 0; sum = 0; previous = -1; }
    double[] samples() {
        double[] result = new double[size];
        for (int i = 0; i < size; i++) result[i] = values[(cursor - size + i + values.length) % values.length];
        return result;
    }
    double mean() {
        return size == 0 ? Double.NaN : sum / size;
    }
}
