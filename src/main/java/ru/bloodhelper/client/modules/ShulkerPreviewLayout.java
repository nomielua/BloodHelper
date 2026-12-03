package ru.bloodhelper.client.modules;

import ru.bloodhelper.client.config.ShulkerPreviewSettings;

/** The tooltip positioner receives the actual scaled bounds, including all empty slots. */
public record ShulkerPreviewLayout(float scale, int width, int height) {
    public static final int COLUMNS = 9, ROWS = 3, SLOTS = COLUMNS * ROWS;
    public static final int CELL = 18, PADDING = 4;
    public static final int WIDTH = COLUMNS * CELL + PADDING * 2;
    public static final int HEIGHT = ROWS * CELL + PADDING * 2;

    public static ShulkerPreviewLayout fit(double requested, int screenWidth, int screenHeight) {
        double maxWidth = Math.max(1, screenWidth - 16);
        double maxHeight = Math.max(1, screenHeight - 48);
        double bound = Math.min(ShulkerPreviewSettings.boundedScale(requested),
                Math.min(maxWidth / WIDTH, maxHeight / HEIGHT));
        float scale = (float)bound;
        // Rounding the transform up to float must not spill one pixel past the viewport.
        if (scale > bound) scale = Math.nextDown(scale);
        return new ShulkerPreviewLayout(scale, (int)Math.ceil(WIDTH * (double)scale), (int)Math.ceil(HEIGHT * (double)scale));
    }

    public static int slotX(int slot) { check(slot); return PADDING + slot % COLUMNS * CELL; }
    public static int slotY(int slot) { check(slot); return PADDING + slot / COLUMNS * CELL; }
    private static void check(int slot) {
        if (slot < 0 || slot >= SLOTS) throw new IndexOutOfBoundsException(slot);
    }
}
