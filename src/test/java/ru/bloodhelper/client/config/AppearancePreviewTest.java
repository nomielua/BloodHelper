package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AppearancePreviewTest {
    @Test void everyExportedWidgetCanBeDrawnInBothPreviewModes() {
        var config = new ClientConfig(); config.sanitize();
        var preview = AppearancePreset.capture(config).preview(config);
        var json = new Gson().toJsonTree(preview).getAsJsonObject();
        for (String id : AppearancePreset.WIDGETS) for (boolean combat : new boolean[]{false, true}) {
            var widget = AppearancePreset.previewWidget(json, id, combat);
            assertNotNull(widget, id);
            var position = widget.getAsJsonObject("position");
            assertNotNull(position, id);
            for (String axis : new String[]{"x", "y", "scale"})
                assertTrue(Double.isFinite(position.get(axis).getAsDouble()), id + "." + axis);
        }
    }
    @Test void combatPreviewUsesHudIdsAndFallsBackToNormalForUnchangedWidgets() {
        var config = new ClientConfig(); config.sanitize();
        config.generalHud.widgets.get("fps").position.x = .15;
        config.combatHud.layout.put("generalHud.fps", new CombatHudSettings.Pose(new ClientConfig.HudPosition(.8, .7), "RIGHT", true));
        config.combatHud.layout.put("music", new CombatHudSettings.Pose(new ClientConfig.HudPosition(.6, .4), "LEFT", false));
        var json = new Gson().toJsonTree(config).getAsJsonObject();
        String before = json.toString();
        assertEquals(.15, AppearancePreset.previewWidget(json, "generalHud.widgets.fps", false).getAsJsonObject("position").get("x").getAsDouble());
        assertEquals(.8, AppearancePreset.previewWidget(json, "generalHud.widgets.fps", true).getAsJsonObject("position").get("x").getAsDouble());
        assertEquals(.6, AppearancePreset.previewWidget(json, "music", true).getAsJsonObject("position").get("x").getAsDouble());
        assertEquals(AppearancePreset.previewWidget(json, "generalHud.widgets.cps", false), AppearancePreset.previewWidget(json, "generalHud.widgets.cps", true));
        assertEquals(before, json.toString());
    }
}
