package ru.bloodhelper.client.lyrics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A short cylindrical roll between actual LRC cues; never invents lyric timing. */
public final class LyricRibbon {
    private String track = "";
    private List<LyricLine> source = List.of();
    private int current = -1, visible = 3;
    private long lastTime = Long.MIN_VALUE, lastFrame, changed;
    private double startShift;
    public static final long DURATION_NS = 360_000_000L;

    public record Row(LyricLine line, double slot, double y, double scaleX, double scaleY,
                      double opacity, double focus, double upcoming, boolean active) { }
    public record Frame(List<Row> rows, int count) {
        public Frame { rows = List.copyOf(rows); }
        public static Frame empty(int count) { return new Frame(List.of(), Math.clamp(count, 1, 3)); }
        public int height() { return 20 + (count - 1) * 17; }
        public int centerOffset() { return 8 + (count == 3 ? 17 : 0); }
    }

    public Frame update(String identity, List<LyricLine> lines, long time, int count,
                        long now, boolean animate) {
        count = Math.clamp(count, 1, 3);
        int index = LrcParser.indexAt(lines, time);
        boolean empty = index < 0 || lines.get(index).text().isBlank();
        long elapsedMs = lastFrame == 0 ? 0 : Math.max(0, (now - lastFrame) / 1_000_000);
        boolean jumped = lastTime != Long.MIN_VALUE
                && (time < lastTime - 180 || time - lastTime > elapsedMs + 650);
        boolean reset = !animate || !track.equals(identity) || source != lines && !source.equals(lines)
                || now < lastFrame || now - lastFrame > 1_500_000_000L || jumped || visible != count;
        if (reset || empty || current < 0 || index != current && index != current + 1) {
            startShift = 0;
            changed = 0;
        } else if (index != current) {
            // Continuing from the previous phase keeps unusually fast adjacent cues continuous.
            startShift = Math.min(2, shift(now) + 1);
            changed = now;
        }
        track = identity;
        source = lines;
        current = empty ? -1 : index;
        lastTime = time;
        lastFrame = now;
        visible = count;
        if (empty) return Frame.empty(count);
        double shift = shift(now);
        var rows = new ArrayList<Row>();
        int first = index;
        // Stop at instrumental gaps, even while a previous line is leaving the viewport.
        while (first > Math.max(0, index - 3) && !lines.get(first - 1).text().isBlank()) first--;
        int last = index;
        while (last < Math.min(lines.size() - 1, index + 1) && !lines.get(last + 1).text().isBlank()) last++;
        for (int i = first; i <= last; i++) {
            double slot = i - index + shift;
            double minimum = count == 3 ? -1.5 : -.52;
            double maximum = count == 1 ? .52 : 1.5;
            if (slot <= minimum || slot >= maximum) continue;
            double angle = slot * .75;
            double cosine = Math.cos(angle);
            // A slightly nearer lower edge gives the incoming line depth as it unfolds.
            double perspective = 1 / (1 + .16 * (1 - cosine) - .055 * Math.sin(angle));
            double focus = Math.max(0, 1 - Math.abs(slot));
            double edge = Math.min(1, Math.min((slot - minimum) * 2, (maximum - slot) * 2));
            double opacity = (slot < 0 ? .40 + .60 * focus : .72 + .28 * focus) * edge;
            rows.add(new Row(lines.get(i), slot, 17 * Math.sin(angle) / Math.sin(.75),
                    (.92 + .08 * cosine) * perspective, Math.max(.12, cosine * perspective),
                    opacity, focus, Math.clamp(slot, 0, 1), i == index));
        }
        // Paint the receding lines first and the focused line last.
        rows.sort(Comparator.comparingDouble(Row::focus));
        return new Frame(rows, count);
    }

    private double shift(long now) {
        if (changed == 0) return 0;
        double t = Math.clamp((now - changed) / (double) DURATION_NS, 0, 1);
        return startShift * (1 - t * t * (3 - 2 * t));
    }

    public void clear() {
        track = ""; source = List.of(); current = -1; lastTime = Long.MIN_VALUE;
        lastFrame = changed = 0; startShift = 0;
    }
}
