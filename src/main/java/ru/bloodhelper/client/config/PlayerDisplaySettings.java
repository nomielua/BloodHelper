package ru.bloodhelper.client.config;

/** Bounded settings for client-only HUD and camera features. */
public final class PlayerDisplaySettings {
    private PlayerDisplaySettings() {}
    public static final class CombatMetric extends ClientConfig.WidgetSettings {
        public int timeoutSeconds = 3;
        public boolean playersOnly = true;
        public CombatMetric() { position = new ClientConfig.HudPosition(.60, .56); }
        public void sanitize() {
            ClientConfig.sanitizeWidget(this, new CombatMetric());
            timeoutSeconds = Math.clamp(timeoutSeconds, 1, 15);
        }
    }
    /** Legacy placement fields are retained solely for loading old profiles. */
    public static final class Saturation extends ClientConfig.WidgetSettings {
        public boolean exhaustion = true, foodPreview = true, healthPreview = true;
        public boolean tooltips = true, tooltipsAlways, offhand = true;
        public Saturation() { position = new ClientConfig.HudPosition(.60, .72); }
    }
    public static final class Hitboxes {
        public boolean enabled, mobs, items, projectiles, eyeHeight = true, direction = true;
        public boolean players = true;
        public boolean boxes = true, others;
        public boolean directionPlayers = true, directionMobs = true, directionItems = false, directionProjectiles = true, directionOthers = false;
        public int color = 0xFF65D9FF, eyeColor = 0xFFFF6666, directionColor = 0xFF6688FF;
        public double directionLength = 1.5;
        public double distance = 32;
        public void sanitize() { color |= 0xFF000000; eyeColor |= 0xFF000000; directionColor |= 0xFF000000;
            directionLength = Double.isFinite(directionLength) ? Math.clamp(directionLength, .1, 4) : 1.5; distance = Double.isFinite(distance) ? Math.clamp(distance, 4, 64) : 32; }
    }
    public static final class FreeLook {
        public boolean enabled, toggle;
        public double sensitivity = 1;
        public void sanitize() { sensitivity = Double.isFinite(sensitivity) ? Math.clamp(sensitivity, .1, 2) : 1; }
    }
    public static final class OtherTiers {
        public boolean enabled, nametags = true, tab = true, icons = true;
        public String provider = "CIS", gamemode = "BEST";
        public String position = "LEFT";
        public void sanitize() {
            if (!java.util.Set.of("CIS", "MC", "PVP", "A", "MY").contains(provider == null ? "" : provider)) provider = "CIS";
            if (gamemode == null || !gamemode.matches("[A-Za-z_]{1,24}")) gamemode = "BEST";
            if (!"RIGHT".equals(position)) position = "LEFT";
        }
    }
}
