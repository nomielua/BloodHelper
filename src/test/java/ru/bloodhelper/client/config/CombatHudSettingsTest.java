package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatHudSettingsTest {
    @Test void newHudPositionsSurviveCombatEditingAndPortableAppearance() throws Exception {
        var config = new ClientConfig(); config.sanitize();
        var keys = new java.util.ArrayList<String>(java.util.List.of("reachDisplay", "comboCounter", "saturation"));
        for (var metric : GeneralHudSettings.Metric.values()) keys.add("generalHud." + metric.key());
        for (String key : keys) {
            var position = new ClientConfig.HudPosition(.2, .3);
            var pose = config.combatHud.ensure(key, position, "CENTER", false);
            pose.position.x = .76;
            assertSame(pose, config.combatHud.ensure(key, position, "LEFT", true));
            assertEquals(.2, position.x);
        }
        var reloaded = new Gson().fromJson(new Gson().toJson(config), ClientConfig.class); reloaded.sanitize();
        var portable = AppearancePreset.decode(AppearancePreset.capture(config).encode()).preview(new ClientConfig());
        for (String key : keys) {
            assertEquals(.76, reloaded.combatHud.layout.get(key).position.x, key);
            assertEquals(.76, portable.combatHud.layout.get(key).position.x, key);
        }
        assertFalse(CombatHudSettings.validKey("generalHud.unknown"));
    }

    @Test void disabledByDefaultAndFirstLayoutCopiesWithoutAliasing() {
        var settings = new CombatHudSettings();
        assertFalse(settings.enabled);
        assertTrue(settings.compactMusic);
        var normal = new ClientConfig.HudPosition(.13, .67);
        normal.scale = .9;
        var combat = settings.ensure("cooldowns", normal, "RIGHT", true);
        assertNotSame(normal, combat.position);
        assertEquals(.13, combat.position.x);
        assertEquals(.67, combat.position.y);
        assertEquals(.9, combat.position.scale);
        assertEquals("RIGHT", combat.alignment);
        assertTrue(combat.bottom);
        combat.position.x = .42;
        normal.y = .2;
        assertEquals(.13, normal.x);
        assertEquals(.67, combat.position.y);
        assertSame(combat, settings.ensure("cooldowns", normal, "LEFT", false));
        assertEquals(.42, combat.position.x);
    }
    @Test void ordinaryAndSplitWidgetsKeepIndependentPositionsAcrossReset() {
        var settings = new CombatHudSettings();
        var normal = new ClientConfig.HudPosition(.15, .63);
        var grouped = settings.ensure("armor", normal, "LEFT", false);
        var head = settings.ensure("armor.head", normal, "LEFT", false);
        var feet = settings.ensure("armor.feet", normal, "LEFT", false);
        var pearl = settings.ensure("itemCounter.minecraft:ender_pearl", normal, "LEFT", false);
        var apple = settings.ensure("itemCounter.minecraft:golden_apple", normal, "LEFT", false);
        assertEquals("RIGHT", head.alignment);
        assertNotEquals(head.position.y, feet.position.y);
        head.position.x = .81; pearl.position.x = .3;
        assertEquals(.73, grouped.position.x);
        assertEquals(.73, feet.position.x);
        assertEquals(.15, apple.position.x);
        assertEquals(.15, normal.x);
        settings.layout.clear();
        assertEquals(.73, settings.ensure("armor.head", normal, "LEFT", false).position.x);
        assertEquals(.15, normal.x);
    }
    @Test void serializedLayoutRetainsEditedPosesAndSanitizesOldOrMalformedProfiles() {
        var gson = new Gson();
        var settings = new CombatHudSettings();
        var pose = settings.ensure("music", new ClientConfig.HudPosition(.5, .035), "CENTER", false);
        pose.position.x = .61; pose.position.scale = 1.2;
        var restored = gson.fromJson(gson.toJson(settings), CombatHudSettings.class);
        restored.sanitize();
        assertEquals(.61, restored.layout.get("music").position.x);
        assertEquals(1.2, restored.layout.get("music").position.scale);
        assertFalse(restored.enabled);
        var old = gson.fromJson("{}", CombatHudSettings.class); old.sanitize();
        assertFalse(old.enabled); assertTrue(old.layout.isEmpty());
        restored.layout.put("itemCounter.invalid", pose);
        restored.layout.put("bad", pose);
        restored.layout.put("effects", null);
        restored.layout.get("music").position.scale = Double.NaN;
        restored.layout.get("music").position.x = -20;
        restored.layout.get("music").alignment = "broken";
        restored.sanitize();
        assertEquals(1, restored.layout.size());
        assertEquals(ClientConfig.DEFAULT_HUD_SCALE, restored.layout.get("music").position.scale);
        assertEquals(0, restored.layout.get("music").position.x);
        assertEquals("LEFT", restored.layout.get("music").alignment);
        restored.layout = null; restored.sanitize(); assertTrue(restored.layout.isEmpty());
    }
    @Test void retainedDeselectedItemPositionsStayBounded() {
        var settings = new CombatHudSettings();
        var normal = new ClientConfig.HudPosition(.5, .5);
        for (int i = 0; i < 1000; i++) settings.ensure("itemCounter.minecraft:item_" + i, normal, "LEFT", false);
        assertEquals(CombatHudSettings.MAX_POSES, settings.layout.size());
        assertTrue(settings.layout.containsKey("itemCounter.minecraft:item_999"));
        settings.sanitize(); assertEquals(CombatHudSettings.MAX_POSES, settings.layout.size());
    }
    @Test void oldAutomaticCooldownPlacementMigratesToNormalExactlyOnce() {
        var c = new ClientConfig();
        c.cooldowns.position.x = .04; c.cooldowns.position.y = .08;
        c.cooldowns.alignment = "RIGHT"; c.cooldowns.bottom = true;
        c.combatHud.layout.put("cooldowns", new CombatHudSettings.Pose(
                new ClientConfig.HudPosition(.27, .36), "LEFT", false));
        c.sanitize();
        var pose = c.combatHud.layout.get("cooldowns");
        assertEquals(.04, pose.position.x); assertEquals(.08, pose.position.y);
        assertEquals("RIGHT", pose.alignment); assertTrue(pose.bottom);
        assertNotSame(c.cooldowns.position, pose.position);
        assertEquals(1, c.combatHud.layoutRevision);
        // A later deliberate edit to the same coordinates is a user layout, not a migration.
        pose.position.x = .27; pose.position.y = .36; pose.alignment = "LEFT"; pose.bottom = false;
        c.sanitize(); assertEquals(.27, pose.position.x);
    }
    @Test void migrationPreservesExistingCustomCombatPlacement() {
        var c = new ClientConfig();
        var custom = new CombatHudSettings.Pose(new ClientConfig.HudPosition(.42, .62), "CENTER", true);
        c.combatHud.layout.put("cooldowns", custom); c.sanitize();
        assertSame(custom, c.combatHud.layout.get("cooldowns"));
        assertEquals(.42, custom.position.x); assertEquals(.62, custom.position.y);
        assertEquals("CENTER", custom.alignment); assertTrue(custom.bottom);
        var reread = new Gson().fromJson(new Gson().toJson(c), ClientConfig.class); reread.sanitize();
        assertEquals(.42, reread.combatHud.layout.get("cooldowns").position.x);
        assertEquals(1, reread.combatHud.layoutRevision);
    }

    @Test void mergingModulesPreservesEveryLegacyCombinationAndNeverReenablesMaster() {
        var gson = new Gson();
        for (boolean timer : new boolean[]{false, true}) for (boolean layout : new boolean[]{false, true}) {
            var c = gson.fromJson("{\"pvp\":{\"enabled\":" + timer
                    + "},\"combatHud\":{\"enabled\":" + layout + "}}", ClientConfig.class);
            c.sanitize();
            assertEquals(timer || layout, c.combatHud.enabled);
            assertEquals(layout, c.combatHud.useCombatLayout);
            assertEquals(timer, c.pvpTimerEnabled());
            assertEquals(layout, c.combatLayoutEnabled());
            c.combatHud.enabled = false;
            c.sanitize();
            assertFalse(c.pvpTimerEnabled());
            assertFalse(c.combatLayoutEnabled());
            var restored = gson.fromJson(gson.toJson(c), ClientConfig.class);
            restored.sanitize();
            assertFalse(restored.combatHud.enabled);
            assertEquals(timer, restored.pvp.enabled);
            assertEquals(layout, restored.combatHud.useCombatLayout);
        }
    }

}
