package ru.bloodhelper.client.hud;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;

class HudWidgetsTest {
    @Test void resetRestoresEveryWidgetAnchorWithoutChangingModuleOrThemeChoices() {
        ClientConfig c = new ClientConfig();
        c.accent = 0xFF337755;
        c.cooldowns.enabled = false;
        c.pvp.enabled = false;
        c.music.enabled = false;
        c.music.lyricsMode = "BOTH";
        c.armor.enabled = false;
        c.armor.durabilityMode = "POINTS";
        c.itemCounter.enabled = false;
        c.itemCounter.items = new java.util.ArrayList<>(List.of("minecraft:wind_charge"));
        c.notifications.enabled = false;
        c.notifications.sound = true;
        c.effects.enabled = false;
        c.performance.enabled = false;
        c.performance.showGraph = false;
        c.session.enabled = false;
        c.session.mode = "MEETUPS";
        c.cooldowns.alignment = "RIGHT";
        c.cooldowns.bottom = true;
        c.pvp.alignment = "LEFT";
        c.pvp.bottom = true;
        for (var settings : List.of(c.armor, c.itemCounter, c.notifications, c.performance, c.session, c.effects, c.waypoints, c.sizeTimer)) {
            settings.alignment = "CENTER";
            settings.bottom = !settings.bottom;
            settings.background = false;
            settings.shadow = false;
        }
        var before = HudWidgets.all(c);
        assertEquals(22, before.size());
        assertEquals(Set.of("cooldowns", "pvp", "music", "armor", "itemCounter", "notifications", "performance", "session", "effects", "waypoints", "sizeTimer", "watermark", "blastLeggings", "generalHud.fps", "generalHud.cps", "generalHud.ram", "generalHud.compass", "generalHud.playtime", "generalHud.days", "generalHud.keys", "generalHud.speed", "comboCounter"),
                before.stream().map(HudWidgets.Widget::key).collect(java.util.stream.Collectors.toSet()));
        for (var widget : before) {
            widget.position().x = .44;
            widget.position().y = .66;
            widget.position().scale = 1.7;
        }

        HudWidgets.reset(c);

        ClientConfig defaults = new ClientConfig();
        for (var widget : HudWidgets.all(c)) {
            var expected = HudWidgets.get(widget.key(), defaults);
            assertEquals(expected.position().x, widget.position().x, widget.key());
            assertEquals(expected.position().y, widget.position().y, widget.key());
            assertEquals(expected.position().scale, widget.position().scale, widget.key());
            assertEquals(expected.alignment(), widget.alignment(), widget.key());
            assertEquals(expected.bottom(), widget.bottom(), widget.key());
            assertNotSame(before.stream().filter(old -> old.key().equals(widget.key())).findFirst().orElseThrow().position(),
                    widget.position(), widget.key());
        }
        assertEquals(0xFF337755, c.accent);
        assertFalse(c.cooldowns.enabled);
        assertFalse(c.pvp.enabled);
        assertFalse(c.music.enabled);
        assertEquals("BOTH", c.music.lyricsMode);
        for (var settings : List.of(c.armor, c.itemCounter, c.notifications, c.performance, c.session, c.effects, c.waypoints, c.sizeTimer)) {
            assertFalse(settings.enabled);
            assertFalse(settings.background);
            assertFalse(settings.shadow);
        }
        assertEquals("POINTS", c.armor.durabilityMode);
        assertEquals(List.of("minecraft:wind_charge"), c.itemCounter.items);
        assertTrue(c.notifications.sound);
        assertFalse(c.performance.showGraph);
        assertEquals("MEETUPS", c.session.mode);
    }

    @Test void separateRegistryContainsOnlyIndependentlyAddressableParts() {
        ClientConfig c = new ClientConfig();
        assertEquals(22, HudWidgets.all(c).size());
        c.armor.layout = "SEPARATE";
        c.itemCounter.layout = "SEPARATE";
        var widgets = HudWidgets.all(c);
        assertEquals(28, widgets.size());
        var keys = widgets.stream().map(HudWidgets.Widget::key).collect(java.util.stream.Collectors.toSet());
        assertEquals(28, keys.size());
        assertFalse(keys.contains("armor"));
        assertFalse(keys.contains("itemCounter"));
        assertTrue(keys.containsAll(Set.of("armor.head", "armor.chest", "armor.legs", "armor.feet",
                "itemCounter.minecraft:totem_of_undying", "itemCounter.minecraft:ender_pearl",
                "itemCounter.minecraft:golden_apple", "itemCounter.minecraft:arrow")));
        assertThrows(IllegalArgumentException.class, () -> HudWidgets.get("armor", c));
        assertThrows(IllegalArgumentException.class, () -> HudWidgets.get("itemCounter", c));
        for (var widget : widgets) {
            if (!widget.key().startsWith("armor.") && !widget.key().startsWith("itemCounter.")) continue;
            assertEquals("LEFT", widget.alignment(), widget.key());
            assertFalse(widget.bottom(), widget.key());
            for (var other : widgets) {
                if (!other.key().equals(widget.key())) assertNotSame(widget.position(), other.position(), widget.key());
            }
        }
        var helmet = HudWidgets.get("armor.head", c).position();
        var chestplate = HudWidgets.get("armor.chest", c).position();
        helmet.x = .81; helmet.y = .19; helmet.scale = 1.8;
        assertSame(helmet, c.armor.partPosition("head"));
        assertEquals(.65, chestplate.scale);
        assertEquals(.65, c.armor.position.scale);

        c.armor.layout = "GROUPED";
        assertEquals(25, HudWidgets.all(c).size());
        assertSame(c.armor.position, HudWidgets.get("armor", c).position());
        assertThrows(IllegalArgumentException.class, () -> HudWidgets.get("armor.head", c));
        c.armor.layout = "SEPARATE";
        assertSame(helmet, HudWidgets.get("armor.head", c).position());
        assertEquals(1.8, HudWidgets.get("armor.head", c).position().scale);
    }

    @Test void separateRegistryFollowsSelectionButKeepsSavedPositionsByItemId() {
        ClientConfig c = new ClientConfig();
        c.itemCounter.layout = "SEPARATE";
        var arrow = HudWidgets.get("itemCounter.minecraft:arrow", c).position();
        arrow.x = .72; arrow.y = .36; arrow.scale = 1.4;
        c.itemCounter.items = new java.util.ArrayList<>(List.of("minecraft:arrow", "minecraft:totem_of_undying"));
        assertSame(arrow, HudWidgets.get("itemCounter.minecraft:arrow", c).position());
        assertEquals(23, HudWidgets.all(c).size()); // Ten other widgets, grouped armor, two selected items.
        c.itemCounter.items.remove("minecraft:arrow");
        assertEquals(22, HudWidgets.all(c).size());
        assertThrows(IllegalArgumentException.class, () -> HudWidgets.get("itemCounter.minecraft:arrow", c));
        c.itemCounter.items.add("minecraft:arrow");
        assertSame(arrow, HudWidgets.get("itemCounter.minecraft:arrow", c).position());
        assertEquals(.72, HudWidgets.get("itemCounter.minecraft:arrow", c).position().x);
        assertEquals(.36, HudWidgets.get("itemCounter.minecraft:arrow", c).position().y);
        assertEquals(1.4, HudWidgets.get("itemCounter.minecraft:arrow", c).position().scale);
    }

    @Test void resetInSeparateModeRestoresAllAnchorsWithoutChangingLayoutOrSelection() {
        ClientConfig c = new ClientConfig();
        c.armor.layout = "SEPARATE";
        c.armor.orientation = "VERTICAL";
        c.armor.showNames = true;
        c.itemCounter.layout = "SEPARATE";
        c.itemCounter.orientation = "VERTICAL";
        c.itemCounter.items = new java.util.ArrayList<>(List.of("minecraft:arrow", "minecraft:wind_charge"));
        c.itemCounter.hideZero = true;
        c.armor.position.scale = 1.8; // Dormant grouped anchors reset too.
        c.itemCounter.position.x = .9;
        c.itemCounter.partPosition("minecraft:totem_of_undying").scale = 1.7;
        var before = HudWidgets.all(c);
        for (var widget : before) {
            widget.position().x = .44;
            widget.position().y = .66;
            widget.position().scale = 1.7;
        }
        HudWidgets.reset(c);

        assertEquals("SEPARATE", c.armor.layout);
        assertEquals("VERTICAL", c.armor.orientation);
        assertTrue(c.armor.showNames);
        assertEquals("SEPARATE", c.itemCounter.layout);
        assertEquals("VERTICAL", c.itemCounter.orientation);
        assertEquals(List.of("minecraft:arrow", "minecraft:wind_charge"), c.itemCounter.items);
        assertTrue(c.itemCounter.hideZero);
        ClientConfig defaults = new ClientConfig();
        defaults.armor.layout = "SEPARATE";
        defaults.itemCounter.layout = "SEPARATE";
        defaults.itemCounter.items = new java.util.ArrayList<>(c.itemCounter.items);
        for (var widget : HudWidgets.all(c)) {
            var expected = HudWidgets.get(widget.key(), defaults);
            assertEquals(expected.position().x, widget.position().x, widget.key());
            assertEquals(expected.position().y, widget.position().y, widget.key());
            assertEquals(expected.position().scale, widget.position().scale, widget.key());
            assertEquals(expected.alignment(), widget.alignment(), widget.key());
            assertEquals(expected.bottom(), widget.bottom(), widget.key());
            assertNotSame(before.stream().filter(old -> old.key().equals(widget.key())).findFirst().orElseThrow().position(),
                    widget.position(), widget.key());
        }
        assertEquals(.65, c.armor.position.scale);
        assertEquals(.5, c.itemCounter.position.x);
        assertEquals(.65, c.itemCounter.partPosition("minecraft:totem_of_undying").scale);
    }
}
