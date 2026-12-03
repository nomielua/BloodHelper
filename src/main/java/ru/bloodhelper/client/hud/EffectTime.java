package ru.bloodhelper.client.hud;

/** Display convention for servers that encode permanent effects as very long finite timers. */
public final class EffectTime {
    public static final int PERMANENT_DISPLAY_TICKS = 24 * 60 * 60 * 20;
    private EffectTime() {}
    public static boolean indefinite(int ticks, boolean infinite) {
        return infinite || ticks >= PERMANENT_DISPLAY_TICKS;
    }
    public static String format(int ticks, boolean infinite) {
        if (indefinite(ticks,infinite)) return "∞";
        long seconds=Math.max(0,((long)ticks+19)/20);
        return seconds/60 + ":" + (seconds%60<10 ? "0" : "") + seconds%60;
    }
}
