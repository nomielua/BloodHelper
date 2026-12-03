package ru.bloodhelper.client.hud;

import ru.bloodhelper.client.config.ClientConfig;

/** Cheap feature gates shared by the renderer and optional HUD-cache integration. */
public final class HudRenderPlan {
    private HudRenderPlan() { }

    public static boolean hasWidgets(ClientConfig c) {
        return c.cooldowns.enabled || c.pvpTimerEnabled() || c.watermark.enabled || c.music.enabled
                || c.armor.enabled || c.itemCounter.enabled || c.generalHud.enabled || c.comboCounter.enabled
                || c.performance.enabled || c.session.enabled || c.notifications.enabled || FeatureAlerts.enabled(c)
                || c.effects.enabled && c.effects.showHud || c.waypoints.enabled || c.sizeTimer.enabled
                || c.combatHud.enabled && c.combatHud.blastLeggings.enabled;
    }

    /** Selecting a menu material alone must not turn off Exordium's vanilla HUD cache. */
    public static boolean requiresLiveHud(ClientConfig c) {
        return "LIQUID_GLASS".equals(c.surfaceStyle)
                && (c.reglassEnabled && c.reglassFullGui || !c.simpleHud && hasWidgets(c));
    }
}
