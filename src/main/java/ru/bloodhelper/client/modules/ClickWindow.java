package ru.bloodhelper.client.modules;

/** Fixed storage, including pathological input rates; repeated GLFW events are ignored by the caller. */
public final class ClickWindow {
    private final long[] times = new long[256];
    private int cursor, size;
    public void press(long now) { times[cursor] = now; cursor = (cursor + 1) % times.length; size = Math.min(size + 1, times.length); }
    public int count(long now) { int n = 0; for (int i = 0; i < size; i++) if (now >= times[i] && now - times[i] < 1_000_000_000L) n++; return n; }
    public void reset() { size = cursor = 0; }
}
