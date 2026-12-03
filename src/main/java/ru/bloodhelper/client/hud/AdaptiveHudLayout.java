package ru.bloodhelper.client.hud;

import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.HudEdgeAnchor;
import ru.bloodhelper.client.config.HudEditorSettings;

/** Preserve nearest-edge margins without mutating normalized legacy coordinates on every resize. */
public final class AdaptiveHudLayout {
    private AdaptiveHudLayout() { }
    public static String key(String widget, boolean combat) { return (combat ? "combat:" : "normal:") + widget; }
    public static HudLayout.Placement place(HudEditorSettings settings, String widget, boolean combat,
            ClientConfig.HudPosition source, String alignment, boolean bottom, HudLayout.Placement natural,
            int screenWidth, int screenHeight) {
        if (!settings.adaptive) return natural;
        String key = key(widget, combat);
        var anchor = settings.edgeAnchors.get(key);
        if (anchor == null || !matches(anchor, source, alignment, bottom)) {
            anchor = capture(source, alignment, bottom, natural, screenWidth, screenHeight);
            if (settings.edgeAnchors.size() < 576 || settings.edgeAnchors.containsKey(key)) settings.edgeAnchors.put(key, anchor);
        }
        double x = switch (anchor.horizontal) {
            case "RIGHT" -> screenWidth - natural.width() - anchor.offsetX;
            case "CENTER" -> (screenWidth - natural.width()) / 2.0 + anchor.offsetX;
            default -> anchor.offsetX;
        };
        double y = "BOTTOM".equals(anchor.vertical) ? screenHeight - natural.height() - anchor.offsetY : anchor.offsetY;
        // Clamping never rewrites the saved margin: shrinking then restoring a window is reversible.
        return new HudLayout.Placement(Math.clamp((int)Math.round(x), 0, Math.max(0, screenWidth - natural.width())),
                Math.clamp((int)Math.round(y), 0, Math.max(0, screenHeight - natural.height())),
                natural.width(), natural.height(), natural.scale());
    }
    private static boolean matches(HudEdgeAnchor a, ClientConfig.HudPosition p, String alignment, boolean bottom) {
        return a.valid() && Double.compare(a.sourceX, p.x) == 0 && Double.compare(a.sourceY, p.y) == 0
                && Double.compare(a.sourceScale, p.scale) == 0 && a.sourceAlignment.equals(alignment) && a.sourceBottom == bottom;
    }
    private static HudEdgeAnchor capture(ClientConfig.HudPosition p, String alignment, boolean bottom,
            HudLayout.Placement box, int width, int height) {
        var a = new HudEdgeAnchor();
        a.sourceX = p.x; a.sourceY = p.y; a.sourceScale = p.scale; a.sourceAlignment = alignment; a.sourceBottom = bottom;
        double center = box.x() + box.width() / 2.0;
        a.horizontal = "CENTER".equals(alignment) && Math.abs(center - width / 2.0) <= width * .15 ? "CENTER"
                : center > width / 2.0 ? "RIGHT" : "LEFT";
        a.vertical = bottom || box.y() + box.height() / 2.0 > height / 2.0 ? "BOTTOM" : "TOP";
        a.offsetX = switch (a.horizontal) {
            case "RIGHT" -> width - box.x() - box.width(); case "CENTER" -> center - width / 2.0; default -> box.x();
        };
        a.offsetY = "BOTTOM".equals(a.vertical) ? height - box.y() - box.height() : box.y();
        return a;
    }
}
