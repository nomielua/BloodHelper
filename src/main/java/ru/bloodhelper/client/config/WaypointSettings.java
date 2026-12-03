package ru.bloodhelper.client.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** User-created places only. Entries are persisted by ConfigStore with the selected profile. */
public final class WaypointSettings extends ClientConfig.WidgetSettings {
    public static final int LIMIT = 256;
    public boolean showWorld = true;
    public boolean showList = true;
    public boolean quickPing = true;
    public int pingSeconds = 15;
    public double worldScale = 1;
    public boolean showDistance = true;
    public boolean showCoordinates = false;
    public int maxVisible = 4;
    public List<Entry> entries = new ArrayList<>();

    public WaypointSettings() { position = new ClientConfig.HudPosition(.02, .16); }

    public static final class Entry {
        public String id = UUID.randomUUID().toString();
        public String name = "Waypoint";
        public String scope = "";
        public String dimension = "minecraft:overworld";
        public int x, y, z;
        public int color = 0xFFE74C66;
        public boolean visible = true;

        public Entry copy() {
            Entry copy = new Entry();
            copy.id = id; copy.name = name; copy.scope = scope; copy.dimension = dimension;
            copy.x = x; copy.y = y; copy.z = z; copy.color = color; copy.visible = visible;
            return copy;
        }
    }

    public void sanitize() {
        maxVisible = Math.clamp(maxVisible, 1, 8);
        pingSeconds = Math.clamp(pingSeconds, 3, 120);
        worldScale = Double.isFinite(worldScale) ? Math.clamp(worldScale, .5, 1.5) : 1;
        if (position == null) position = new ClientConfig.HudPosition(.02, .16);
        position.x = Double.isFinite(position.x) ? Math.clamp(position.x, 0, 1) : .02;
        position.y = Double.isFinite(position.y) ? Math.clamp(position.y, 0, 1) : .16;
        position.scale = Double.isFinite(position.scale)
                ? Math.clamp(position.scale, ClientConfig.MIN_HUD_SCALE, ClientConfig.MAX_HUD_SCALE) : ClientConfig.DEFAULT_HUD_SCALE;
        if (!List.of("LEFT", "CENTER", "RIGHT").contains(alignment == null ? "" : alignment)) alignment = "LEFT";
        List<Entry> clean = new ArrayList<>();
        var identifiers = new HashSet<String>();
        if (entries != null) for (Entry entry : entries) {
            if (entry == null || entry.scope == null || !entry.scope.matches("(?:local|remote|session):[0-9a-f]{64}")
                    || entry.dimension == null || !entry.dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || !validCoordinates(entry.x, entry.y, entry.z)) continue;
            if (entry.id == null || !entry.id.matches("[a-zA-Z0-9_-]{1,64}") || !identifiers.add(entry.id)) {
                entry.id = UUID.randomUUID().toString(); identifiers.add(entry.id);
            }
            entry.name = cleanName(entry.name);
            entry.color |= 0xFF000000;
            clean.add(entry);
            if (clean.size() == LIMIT) break;
        }
        entries = clean;
    }

    public static boolean validCoordinates(int x, int y, int z) {
        return x >= -30_000_000 && x <= 30_000_000 && z >= -30_000_000 && z <= 30_000_000
                && y >= -2048 && y <= 2048;
    }

    public static String cleanName(String value) {
        if (value == null) return "Waypoint";
        StringBuilder clean = new StringBuilder();
        value.codePoints().filter(c -> !Character.isISOControl(c) && c != 0xA7)
                .limit(48).forEach(clean::appendCodePoint);
        String name = clean.toString().strip();
        return name.isEmpty() ? "Waypoint" : name;
    }
}
