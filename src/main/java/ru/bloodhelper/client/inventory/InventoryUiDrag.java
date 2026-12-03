package ru.bloodhelper.client.inventory;

import ru.bloodhelper.client.config.InventoryUiSettings.Position;

/** A captured edge drag must consume movement and release even outside the panel. */
public final class InventoryUiDrag {
    private Position position;
    private double offsetX, offsetY;
    private int width, height;
    public boolean active() { return position != null; }
    public void begin(Position target, double mouseX, double mouseY, int x, int y, int w, int h) {
        position = target; offsetX = mouseX - x; offsetY = mouseY - y; width = w; height = h;
    }
    public boolean move(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (!active()) return false;
        position.move(mouseX - offsetX, mouseY - offsetY, screenWidth, screenHeight, width, height);
        return true;
    }
    public boolean end() { boolean was = active(); position = null; return was; }
}
