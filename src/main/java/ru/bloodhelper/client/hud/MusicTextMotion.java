package ru.bloodhelper.client.hud;

import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** Display-only text movement; never shifts the song clock or a lyric cue. */
public final class MusicTextMotion {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private MusicTextMotion() { }

    /** One bounded current-cue cache; never reveal half an accent, flag or ZWJ sequence. */
    public static final class Reveal {
        private String text = "";
        private int[] ends = new int[0];

        public String prefix(String value, double fraction) {
            if (!text.equals(value)) {
                text = value;
                ends = GRAPHEME.matcher(text).results().mapToInt(MatchResult::end).toArray();
            }
            double progress = Double.isFinite(fraction) ? Math.clamp(fraction, 0, 1) : 0;
            int count = (int) Math.ceil(ends.length * progress);
            return count == 0 ? "" : text.substring(0, ends[count - 1]);
        }
    }

    @FunctionalInterface
    public interface GradientDraw {
        void draw(String completeText, int clipLeft, int clipRight, double blend);
    }

    /** Color the complete shaped run through bounded adjacent clips, never isolated letters.
     * Kerning/ligatures/combining marks must be identical to a non-gradient draw. */
    public static void gradient(String text, double x, double width, GradientDraw draw) {
        if (text.isEmpty() || !Double.isFinite(x) || !Double.isFinite(width) || width <= 0) return;
        int left = (int) Math.floor(x) - 2, right = (int) Math.ceil(x + width) + 2;
        int bands = Math.min(16, right - left);
        for (int i = 0; i < bands; i++) {
            int from = left + (right - left) * i / bands;
            int to = left + (right - left) * (i + 1) / bands;
            draw.draw(text, from, to, .15 + .55 * i / Math.max(1, bands - 1));
        }
    }

    /** Short lines remain centered. Long lines show their beginning before moving left. */
    public static double offset(double textWidth, double viewport, double elapsedSeconds,
                                double cueSeconds, boolean repeat) {
        if (!Double.isFinite(textWidth) || !Double.isFinite(viewport) || viewport <= 0) return 0;
        double overflow = textWidth - viewport;
        if (overflow <= 0) return (viewport - textWidth) * .5;
        double elapsed = Double.isFinite(elapsedSeconds) ? Math.max(0, elapsedSeconds) : 0;
        cueSeconds = Double.isFinite(cueSeconds) ? Math.max(0, cueSeconds) : 0;
        double hold = repeat ? 1.35 : Math.min(.7, Math.max(0, cueSeconds) * .12);
        double travel = repeat ? Math.max(1.2, overflow / 22) : Math.max(.25, cueSeconds - hold - .3);
        if (repeat) {
            double returnTime = Math.max(.6, Math.min(1.4, travel * .25));
            double cycle = hold + travel + 1.1 + returnTime;
            elapsed %= cycle;
            if (elapsed > hold + travel + 1.1) {
                double back = smooth((elapsed - hold - travel - 1.1) / returnTime);
                return -overflow * (1 - back);
            }
        }
        return -overflow * smooth((elapsed - hold) / travel);
    }

    private static double smooth(double t) { t = Math.clamp(t,0,1); return t*t*(3-2*t); }
}
