package ru.bloodhelper.client.config;

/** Compact styled overlay; all measurements are optional and the module starts disabled. */
public final class WatermarkSettings extends ClientConfig.WidgetSettings {
    public String text = "BloodHelper";
    public boolean showFps = true;
    public boolean showPing = true;
    public boolean showServer = true;
    public boolean showCoordinates = false;
    public boolean showClock = false;
    public boolean showSession = false;
    public boolean showOnline = false;
    public String layout = "GROUPED";
    public java.util.Map<String, ClientConfig.HudPosition> parts = new java.util.LinkedHashMap<>();
    public ClientConfig.HudPosition partPosition(String key) {
        int index = switch (key) { case "fps" -> 1; case "ping" -> 2; case "server" -> 3; case "coordinates" -> 4; case "clock" -> 5; case "session" -> 6; case "online" -> 7; default -> 0; };
        return parts.computeIfAbsent(key, ignored -> new ClientConfig.HudPosition(.03 + (index % 4) * .24, .025 + (index / 4) * .07));
    }
    public int panelVersion = 0;
    public int placementVersion = 0;

    public WatermarkSettings() {
        position = new ClientConfig.HudPosition(.5, .02);
        alignment = "CENTER";
    }
    public void sanitize() {
        if (parts == null) parts = new java.util.LinkedHashMap<>();
        parts.entrySet().removeIf(e -> e.getKey() == null || !java.util.Set.of("brand","fps","ping","server","coordinates","clock","session","online").contains(e.getKey()) || e.getValue() == null);
        parts.values().forEach(p -> {
            p.x = Double.isFinite(p.x) ? Math.clamp(p.x, 0, 1) : .02;
            p.y = Double.isFinite(p.y) ? Math.clamp(p.y, 0, 1) : .02;
            p.scale = Double.isFinite(p.scale) ? Math.clamp(p.scale, ClientConfig.MIN_HUD_SCALE, ClientConfig.MAX_HUD_SCALE) : ClientConfig.DEFAULT_HUD_SCALE;
        });
        text = cleanText(text);
        if (!"SEPARATE".equals(layout)) layout = "GROUPED";
        // The old text-only renderer forced false and exposed no background control.
        if (panelVersion < 1) { background = true; panelVersion = 1; }
        // Only the unchanged legacy default moves. Custom anchors/scales survive updates.
        if (placementVersion < 1) {
            if (position != null && position.x == .02 && position.y == .02
                    && position.scale == ClientConfig.DEFAULT_HUD_SCALE
                    && "LEFT".equals(alignment) && !bottom) {
                position.x = .5;
                alignment = "CENTER";
            }
            placementVersion = 1;
        }
    }
    public static String cleanText(String value) {
        if (value == null) return "BloodHelper";
        String clean = value.replaceAll("§.", "").replaceAll("[\\p{Cntrl}\\p{Cf}]", "").strip();
        return clean.codePoints().limit(48).collect(StringBuilder::new, StringBuilder::appendCodePoint,
                StringBuilder::append).toString();
    }
}
