package ru.bloodhelper.client.config;

/** Part of Combat HUD; position and scale are also editable by dragging its icon. */
public final class BlastLeggingsSettings extends ClientConfig.WidgetSettings {
    public boolean onlyInCombat = false;
    public boolean showLevel = true;
    public BlastLeggingsSettings() {
        enabled = false;
        position = new ClientConfig.HudPosition(.535, .50);
        position.scale = 1;
        background = false;
    }
    public void sanitize() {
        if (position == null) position = new BlastLeggingsSettings().position;
        position.x = Double.isFinite(position.x) ? Math.clamp(position.x, 0, 1) : .535;
        position.y = Double.isFinite(position.y) ? Math.clamp(position.y, 0, 1) : .50;
        position.scale = Double.isFinite(position.scale) ? Math.clamp(position.scale, ClientConfig.MIN_HUD_SCALE, ClientConfig.MAX_HUD_SCALE) : 1;
        alignment = "LEFT"; bottom = false;
    }
}
