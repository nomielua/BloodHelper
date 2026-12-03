package ru.bloodhelper.client.hud;

import ru.bloodhelper.client.config.ClientConfig;

/** Shared geometry for painting, editor bounds and music controls. */
public final class HudLayout {
    public record Placement(int x, int y, int width, int height, double scale) {}
    private HudLayout() {}

    /** Quantize both edges identically so adjacent controls cannot overlap after scaling. */
    public static Placement clip(Placement box, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0 || !Double.isFinite(box.scale()) || box.scale() <= 0) return null;
        int left = Math.max(box.x(), box.x() + (int)Math.round(x * box.scale()));
        int top = Math.max(box.y(), box.y() + (int)Math.round(y * box.scale()));
        int right = Math.min(box.x() + box.width(), box.x() + (int)Math.round((x + width) * box.scale()));
        int bottom = Math.min(box.y() + box.height(), box.y() + (int)Math.round((y + height) * box.scale()));
        return right > left && bottom > top ? new Placement(left, top, right - left, bottom - top, box.scale()) : null;
    }

    public static double scale(int screenWidth, int screenHeight, int width, int height, double requested) {
        double safe = Double.isFinite(requested) ? Math.clamp(requested, ClientConfig.MIN_HUD_SCALE, ClientConfig.MAX_HUD_SCALE) : ClientConfig.DEFAULT_HUD_SCALE;
        // Minecraft GUI Scale changes the logical viewport. Keep the default eight-widget
        // layout proportional on small viewports, while retaining each user's scale multiplier.
        safe *= Math.min(1, Math.min(Math.max(1, screenWidth) / 640.0, Math.max(1, screenHeight) / 400.0));
        return Math.min(safe, Math.min(Math.max(1, screenWidth - 4) / (double)Math.max(1, width),
                Math.max(1, screenHeight - 4) / (double)Math.max(1, height)));
    }

    public static Placement place(int screenWidth, int screenHeight, int width, int height,
                                  double requestedScale, double anchorX, double anchorY,
                                  String alignment, boolean bottom) {
        double scale = scale(screenWidth, screenHeight, width, height, requestedScale);
        int scaledWidth = (int)Math.ceil(width * scale), scaledHeight = (int)Math.ceil(height * scale);
        int x = (int)(screenWidth * anchorX) - ("CENTER".equals(alignment) ? scaledWidth / 2
                : "RIGHT".equals(alignment) ? scaledWidth : 0);
        int y = bottom ? (int)(screenHeight * (1 - anchorY)) - scaledHeight : (int)(screenHeight * anchorY);
        x = Math.clamp(x, 0, Math.max(0, screenWidth - scaledWidth));
        y = Math.clamp(y, 0, Math.max(0, screenHeight - scaledHeight));
        return new Placement(x, y, scaledWidth, scaledHeight, scale);
    }
}
