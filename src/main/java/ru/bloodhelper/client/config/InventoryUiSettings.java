package ru.bloodhelper.client.config;

/** Positions use the available screen space, so UI scale/resolution changes keep controls reachable. */
public final class InventoryUiSettings {
    public Position layoutsButton = new Position();
    public Position layoutsPanel = new Position();
    public Position slotLocks = new Position();
    public static final class Position {
        public boolean moved;
        public double x, y;
        public int x(int fallback, int screen, int width) { return coordinate(moved, x, fallback, screen, width); }
        public int y(int fallback, int screen, int height) { return coordinate(moved, y, fallback, screen, height); }
        private static int coordinate(boolean moved, double fraction, int fallback, int screen, int size) {
            int room = Math.max(0, screen - size - 4);
            return 2 + (moved ? (int)Math.round(Math.clamp(Double.isFinite(fraction) ? fraction : 0, 0, 1) * room)
                    : Math.clamp(fallback - 2, 0, room));
        }
        public void move(double left, double top, int screenWidth, int screenHeight, int width, int height) {
            moved = true;
            x = Math.clamp((left - 2) / Math.max(1, screenWidth - width - 4), 0, 1);
            y = Math.clamp((top - 2) / Math.max(1, screenHeight - height - 4), 0, 1);
        }
        void sanitize() { x = Double.isFinite(x) ? Math.clamp(x, 0, 1) : 0; y = Double.isFinite(y) ? Math.clamp(y, 0, 1) : 0; }
    }
    public void sanitize() {
        if (layoutsButton == null) layoutsButton = new Position();
        if (layoutsPanel == null) layoutsPanel = new Position();
        if (slotLocks == null) slotLocks = new Position();
        layoutsButton.sanitize(); layoutsPanel.sanitize(); slotLocks.sanitize();
    }
}
