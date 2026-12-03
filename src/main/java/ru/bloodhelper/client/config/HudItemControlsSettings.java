package ru.bloodhelper.client.config;

/** Local presentation controls. Every renderer retains vanilla behavior until opted in. */
public final class HudItemControlsSettings {
    public enum Edge { TOP, BOTTOM }
    public enum HealthStyle { HEARTS, BAR, NUMBER }
    public static class Placement {
        public boolean enabled;
        /** Fractions of available space, so resizing cannot push the element off-screen. */
        public double x = .5, y = .5, scale = 1;
        public Placement() { }
        public Placement(double x, double y) { this.x = x; this.y = y; }
        public void sanitize() { x = bounded(x, 0, 1, .5); y = bounded(y, 0, 1, .5); scale = bounded(scale, .25, 3, 1); }
    }
    public static final class Hotbar {
        public boolean markersEnabled, keysEnabled;
        public int[] colors = {0xFF6565, 0xFFA85B, 0xFFE169, 0x8FE373, 0x62DFC6, 0x69BEFF, 0xA58BFF, 0xEF91D9, 0xFFFFFF};
        public boolean[] marked = {true, true, true, true, true, true, true, true, true};
        public double markerOpacity = .8, keyOpacity = .9, keyScale = .65;
        public Edge markerEdge = Edge.BOTTOM, keyEdge = Edge.TOP;
        public int keyOffset = 0;
        public void sanitize() {
            if (colors == null || colors.length != 9) colors = new Hotbar().colors;
            if (marked == null || marked.length != 9) marked = new Hotbar().marked;
            for (int i = 0; i < colors.length; i++) colors[i] &= 0xFFFFFF;
            markerOpacity = bounded(markerOpacity, 0, 1, .8); keyOpacity = bounded(keyOpacity, 0, 1, .9);
            keyScale = bounded(keyScale, .35, 1.5, .65); keyOffset = Math.clamp(keyOffset, -20, 20);
            if (markerEdge == null) markerEdge = Edge.BOTTOM;
            if (keyEdge == null) keyEdge = Edge.TOP;
        }
    }
    public static final class Totem extends Placement {
        public int durationTicks = 40;
        @Override public void sanitize() { super.sanitize(); durationTicks = Math.clamp(durationTicks, 5, 120); }
    }
    public static final class Scoreboard extends Placement {
        public int backgroundColor = 0x111116, lineSpacing = 2;
        public double backgroundOpacity = .35;
        public Scoreboard() { super(.98, .4); }
        @Override public void sanitize() { super.sanitize(); backgroundColor &= 0xFFFFFF; backgroundOpacity = bounded(backgroundOpacity, 0, 1, .35); lineSpacing = Math.clamp(lineSpacing, 0, 12); }
    }
    public static final class Health extends Placement {
        public HealthStyle style = HealthStyle.HEARTS;
        public boolean replaceVanilla = true;
        public Health() { super(.5, .78); }
        @Override public void sanitize() { super.sanitize(); if (style == null) style = HealthStyle.HEARTS; }
    }
    public Hotbar hotbar = new Hotbar();
    public Totem totem = new Totem();
    public Scoreboard scoreboard = new Scoreboard();
    public Health health = new Health();
    public Placement titles = new Placement(.5, .5);
    public Placement actionbar = new Placement(.5, .85);
    public void sanitize() {
        if (hotbar == null) hotbar = new Hotbar(); hotbar.sanitize();
        if (totem == null) totem = new Totem(); totem.sanitize();
        if (scoreboard == null) scoreboard = new Scoreboard(); scoreboard.sanitize();
        if (health == null) health = new Health(); health.sanitize();
        if (titles == null) titles = new Placement(.5, .5); titles.sanitize();
        if (actionbar == null) actionbar = new Placement(.5, .85); actionbar.sanitize();
    }
    public static double bounded(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
    public record Box(float x, float y, float scale) { }
    public static Box fit(Placement p, int viewportWidth, int viewportHeight, double width, double height) {
        double scale = Math.max(.001, Math.min(p.scale, Math.min(Math.max(1, viewportWidth) / Math.max(1, width), Math.max(1, viewportHeight) / Math.max(1, height))));
        return new Box(placed(p.x, viewportWidth, width * scale), placed(p.y, viewportHeight, height * scale), (float)scale);
    }
    public static float placed(double fraction, int viewport, double extent) {
        return (float)(bounded(fraction, 0, 1, .5) * Math.max(0, viewport - Math.max(0, extent)));
    }
}
