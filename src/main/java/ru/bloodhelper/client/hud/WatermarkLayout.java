package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Measured capsules share the same bounds for drawing, dragging and anchoring. */
public final class WatermarkLayout {
    public static final int HEIGHT = 26, GAP = 6, TEXT_X = 28, RIGHT_PAD = 10;
    public static final int GROUP_PAD = 4, GROUP_ROW_GAP = 4;
    public record Cell(WatermarkText.Kind kind, String text, int x, int y, int width) {}
    public record Layout(List<Cell> cells, int width, int height, boolean separate) {}
    private WatermarkLayout() {}

    public static Layout create(List<WatermarkText.Part> parts, int maxWidth, ToIntFunction<String> measure) {
        return create(parts, maxWidth, false, measure);
    }
    public static Layout create(List<WatermarkText.Part> parts, int maxWidth, boolean separate,
                                ToIntFunction<String> measure) {
        if (parts.isEmpty()) return new Layout(List.of(), 0, 0, separate);
        int padding = separate ? 0 : GROUP_PAD;
        int gap = separate ? GAP : 0;
        int rowGap = separate ? GAP : GROUP_ROW_GAP;
        int limit = Math.max(TEXT_X + RIGHT_PAD + measure.applyAsInt("…"), maxWidth - padding * 2);
        var cells = new ArrayList<Cell>();
        int x = 0, y = 0, width = 0;
        for (var part : parts) {
            int cap = Math.min(limit, switch (part.kind()) {
                case BRAND -> 150;
                case SERVER -> 172;
                case COORDINATES -> 300;
                default -> 158;
            });
            String text = fit(part.text(), cap - TEXT_X - RIGHT_PAD, measure);
            // FPS/ping digit changes should not make the neighbouring capsules jump.
            String reserve = switch (part.kind()) {
                case FPS -> "999 FPS";
                case PING -> "999 Ping";
                case CLOCK -> "00:00";
                default -> "";
            };
            int cellWidth = Math.min(cap, TEXT_X + RIGHT_PAD
                    + Math.max(measure.applyAsInt(text), measure.applyAsInt(reserve)));
            if (x > 0 && x + cellWidth > limit) { x = 0; y += HEIGHT + rowGap; }
            cells.add(new Cell(part.kind(), text, x + padding, y + padding, cellWidth));
            width = Math.max(width, x + cellWidth);
            x += cellWidth + gap;
        }
        return new Layout(List.copyOf(cells), width + padding * 2, y + HEIGHT + padding * 2, separate);
    }

    private static String fit(String text, int width, ToIntFunction<String> measure) {
        if (measure.applyAsInt(text) <= width) return text;
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String shortened = text.substring(0, end) + "…";
            if (measure.applyAsInt(shortened) <= width) return shortened;
        }
        return "…";
    }
}
