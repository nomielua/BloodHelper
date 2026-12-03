package ru.bloodhelper.client.gui;

/**
 * Optional CPU submission timings for this mod's menu/HUD. They do not measure
 * asynchronous GPU execution, total Minecraft frame time or server performance.
 */
public final class RenderMetrics {
    public record Snapshot(double guiMs, double hudMs, int guiSamples, int hudSamples,
                           long glassCaptures, long blurPasses, long blurPixels) { }
    private static final Samples GUI = new Samples(120);
    private static final Samples HUD = new Samples(120);
    private static long captures, passes, pixels, publishedAt;
    private static boolean collecting;
    private static Snapshot published = new Snapshot(Double.NaN, Double.NaN, 0, 0, 0, 0, 0);

    private RenderMetrics() { }

    /** Zero when disabled; callers always pair with endMenu/endHud in finally. */
    public static long begin() {
        boolean enabled = RenderQuality.diagnostics();
        if (collecting != enabled) { clear(); collecting = enabled; }
        return enabled ? System.nanoTime() : 0;
    }
    public static void endMenu(long start) { if (start != 0) GUI.add(System.nanoTime() - start); }
    public static void endHud(long start) { if (start != 0) HUD.add(System.nanoTime() - start); }
    static void capture() { if (collecting) captures++; }
    static void blur(long processedPixels) { if (collecting) { passes += 2; pixels += processedPixels; } }

    /** Refresh display text at most four times per second, without per-frame arrays/sorting. */
    public static Snapshot snapshot() {
        long now = System.nanoTime();
        if (now - publishedAt >= 250_000_000L) {
            published = new Snapshot(GUI.meanMillis(), HUD.meanMillis(), GUI.size(), HUD.size(), captures, passes, pixels);
            publishedAt = now;
        }
        return published;
    }
    public static void clear() {
        GUI.clear(); HUD.clear(); captures = passes = pixels = publishedAt = 0;
        published = new Snapshot(Double.NaN, Double.NaN, 0, 0, 0, 0, 0);
    }

    /** Primitive bounded window, independently tested without a running Minecraft client. */
    static final class Samples {
        private final long[] values;
        private int next, count;
        private long sum;
        Samples(int capacity) {
            if (capacity < 1) throw new IllegalArgumentException("capacity");
            values = new long[capacity];
        }
        void add(long nanos) {
            // Suspended/debugger frames are not meaningful render samples.
            if (nanos < 0 || nanos > 10_000_000_000L) return;
            if (count == values.length) sum -= values[next]; else count++;
            values[next] = nanos; sum += nanos; next = (next + 1) % values.length;
        }
        int size() { return count; }
        double meanMillis() { return count == 0 ? Double.NaN : sum / (count * 1_000_000.0); }
        void clear() { next = count = 0; sum = 0; }
    }
}
