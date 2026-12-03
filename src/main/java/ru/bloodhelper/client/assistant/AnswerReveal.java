package ru.bloodhelper.client.assistant;

/** Time-based presentation only; inference and documentation stay unchanged. Unicode-safe, no worker. */
public final class AnswerReveal {
    private long start;
    private int length;
    private boolean animate;
    public void begin(String text, long now, boolean enabled) {
        start = now; length = text.codePointCount(0, text.length()); animate = enabled;
    }
    public int visible(long now) {
        if (!animate) return length;
        double elapsed = Math.max(0, now-start) / 1_000_000_000.0;
        return Math.min(length, (int)(elapsed * Math.max(105, length / 4.0)));
    }
    public boolean active(long now) { return visible(now) < length; }
    public void finish() { animate = false; }
    public static String prefix(String text, int points) {
        int count = Math.min(Math.max(0, points), text.codePointCount(0, text.length()));
        return text.substring(0, text.offsetByCodePoints(0, count));
    }
}
