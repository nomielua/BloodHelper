package ru.bloodhelper.client.config;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HudCustomizationConfigTest {
    @TempDir Path temporary;

    @Test void oldCooldownConfigGetsCompactCardsWithoutResettingItsPositionOrDetailedPreferences() throws Exception {
        Path directory = temporary.resolve("bloodhelper"); Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), """
                {"schemaVersion":4,"cooldowns":{"enabled":true,"showNames":false,"showProgress":true,
                 "alignment":"RIGHT","bottom":true,"position":{"x":0.73,"y":0.29,"scale":1.4}}}
                """);
        ConfigStore.init(temporary);
        var c = ConfigStore.get().cooldowns;
        assertEquals("COMPACT", c.layout); assertTrue(c.enabled); assertFalse(c.showNames); assertTrue(c.showProgress);
        assertPosition(c.position, .73, .29, 1.4); assertEquals("RIGHT", c.alignment); assertTrue(c.bottom);
        c.layout = "DETAILED"; ConfigStore.save(); ConfigStore.init(temporary);
        c = ConfigStore.get().cooldowns;
        assertEquals("DETAILED", c.layout); assertPosition(c.position, .73, .29, 1.4);
        assertFalse(c.showNames); assertTrue(c.showProgress);
        c.layout = "COMPACT"; ConfigStore.save(); ConfigStore.init(temporary);
        assertEquals("COMPACT", ConfigStore.get().cooldowns.layout);
    }

    @Test void profileAndRestartPreserveGroupedPositionsSeparatePartsAndMusicScale() throws Exception {
        ConfigStore.init(temporary);
        ClientConfig c = ConfigStore.get();
        c.armor.layout = "SEPARATE";
        c.armor.orientation = "VERTICAL";
        c.armor.showNames = true;
        c.armor.position = position(.31, .43, .9);
        c.armor.parts.put("head", position(.71, .17, 1.75));
        c.armor.parts.put("feet", position(.11, .81, .4));
        c.itemCounter.layout = "SEPARATE";
        c.itemCounter.orientation = "VERTICAL";
        c.itemCounter.position = position(.62, .14, 1.1);
        c.itemCounter.items = new ArrayList<>(List.of("minecraft:arrow", "minecraft:totem_of_undying"));
        c.itemCounter.parts.put("minecraft:arrow", position(.13, .71, 1.9));
        c.itemCounter.parts.put("minecraft:totem_of_undying", position(.59, .23, .8));
        c.itemCounter.parts.put("minecraft:wind_charge", position(.82, .39, 1.2));
        c.music.position.scale = 1.45;
        c.surfaceStyle = "MATTE";
        c.glassBlur = 9;
        c.glassRefraction = 5;
        ConfigStore.saveProfile("Split HUD");

        c.armor.layout = "GROUPED";
        c.itemCounter.parts.clear();
        c.music.position.scale = .35;
        assertTrue(ConfigStore.loadProfile("Split HUD"));
        ConfigStore.init(temporary); // A loaded profile becomes the active config on disk.
        ClientConfig loaded = ConfigStore.get();
        assertEquals("SEPARATE", loaded.armor.layout);
        assertEquals("VERTICAL", loaded.armor.orientation);
        assertTrue(loaded.armor.showNames);
        assertPosition(loaded.armor.position, .31, .43, .9);
        assertPosition(loaded.armor.partPosition("head"), .71, .17, 1.75);
        assertPosition(loaded.armor.partPosition("feet"), .11, .81, .4);
        assertEquals("SEPARATE", loaded.itemCounter.layout);
        assertEquals("VERTICAL", loaded.itemCounter.orientation);
        assertPosition(loaded.itemCounter.position, .62, .14, 1.1);
        assertEquals(List.of("minecraft:arrow", "minecraft:totem_of_undying"), loaded.itemCounter.items);
        assertPosition(loaded.itemCounter.partPosition("minecraft:arrow"), .13, .71, 1.9);
        assertPosition(loaded.itemCounter.partPosition("minecraft:totem_of_undying"), .59, .23, .8);
        assertPosition(loaded.itemCounter.partPosition("minecraft:wind_charge"), .82, .39, 1.2);
        assertEquals(1.45, loaded.music.position.scale);
        assertEquals("MATTE", loaded.surfaceStyle);
        assertEquals(9, loaded.glassBlur);
        assertEquals(5, loaded.glassRefraction);
    }

    @Test void itemAnchorsFollowIdsAcrossReorderingDeselectingRestartAndReselecting() {
        ConfigStore.init(temporary);
        ClientConfig c = ConfigStore.get();
        c.itemCounter.layout = "SEPARATE";
        var arrow = c.itemCounter.partPosition("minecraft:arrow");
        arrow.x = .77; arrow.y = .63; arrow.scale = 1.6;
        var totem = c.itemCounter.partPosition("minecraft:totem_of_undying");
        totem.x = .12; totem.y = .32; totem.scale = .45;
        c.itemCounter.items = new ArrayList<>(List.of("minecraft:arrow", "minecraft:totem_of_undying"));
        c.sanitize();
        assertSame(arrow, c.itemCounter.partPosition("minecraft:arrow"));
        assertSame(totem, c.itemCounter.partPosition("minecraft:totem_of_undying"));

        c.itemCounter.items.remove("minecraft:arrow");
        ConfigStore.save();
        ConfigStore.init(temporary);
        c = ConfigStore.get();
        assertEquals(List.of("minecraft:totem_of_undying"), c.itemCounter.items);
        assertTrue(c.itemCounter.parts.containsKey("minecraft:arrow"));
        c.itemCounter.items.add("minecraft:arrow");
        c.sanitize();
        assertPosition(c.itemCounter.partPosition("minecraft:arrow"), .77, .63, 1.6);
        assertPosition(c.itemCounter.partPosition("minecraft:totem_of_undying"), .12, .32, .45);
        assertNotSame(c.itemCounter.partPosition("minecraft:arrow"), c.itemCounter.partPosition("minecraft:totem_of_undying"));
    }

    @Test void malformedLayoutsNullPartMapsAndInvalidPartCoordinatesRecoverSafely() {
        ClientConfig c = new ClientConfig();
        c.cooldowns.layout = null;
        c.armor.layout = "ROW";
        c.armor.orientation = null;
        c.armor.parts = null;
        c.itemCounter.layout = null;
        c.itemCounter.orientation = "DIAGONAL";
        c.itemCounter.parts = null;
        c.sanitize();
        assertEquals("COMPACT", c.cooldowns.layout);
        assertEquals("GROUPED", c.armor.layout);
        assertEquals("HORIZONTAL", c.armor.orientation);
        assertEquals("GROUPED", c.itemCounter.layout);
        assertEquals("HORIZONTAL", c.itemCounter.orientation);
        assertEquals(Set.of("head", "chest", "legs", "feet"), c.armor.parts.keySet());
        assertTrue(c.itemCounter.parts.keySet().containsAll(c.itemCounter.items));

        c.armor.parts.put(null, position(.1, .2, 1));
        c.armor.parts.put("elytra", position(.1, .2, 1));
        c.armor.parts.put("head", null);
        c.armor.parts.put("chest", position(Double.NaN, Double.POSITIVE_INFINITY, Double.NaN));
        c.armor.parts.put("feet", position(-1, 2, 9));
        c.itemCounter.parts = new LinkedHashMap<>();
        c.itemCounter.parts.put(null, position(.1, .2, 1));
        c.itemCounter.parts.put("../escape", position(.1, .2, 1));
        c.itemCounter.parts.put("minecraft:arrow", position(-3, 5, -1));
        c.itemCounter.parts.put("minecraft:wind_charge", null);
        c.sanitize();
        assertEquals(Set.of("head", "chest", "legs", "feet"), c.armor.parts.keySet());
        assertNotNull(c.armor.partPosition("head"));
        var defaultChest = new ClientConfig().armor.partPosition("chest");
        assertPosition(c.armor.partPosition("chest"), defaultChest.x, defaultChest.y, ClientConfig.DEFAULT_HUD_SCALE);
        assertPosition(c.armor.partPosition("feet"), 0, 1, ClientConfig.MAX_HUD_SCALE);
        assertFalse(c.itemCounter.parts.containsKey(null));
        assertFalse(c.itemCounter.parts.containsKey("../escape"));
        assertPosition(c.itemCounter.partPosition("minecraft:arrow"), 0, 1, ClientConfig.MIN_HUD_SCALE);
        assertNotNull(c.itemCounter.parts.get("minecraft:wind_charge"));
    }

    @Test void retainedItemAnchorHistoryIsBoundedWithoutEvictingSelectedItems() {
        ClientConfig c = new ClientConfig();
        c.itemCounter.items = new ArrayList<>(List.of("minecraft:arrow"));
        for (int i = 0; i < 300; i++) c.itemCounter.parts.put("test:item_" + i, position(.2, .3, 1));
        c.itemCounter.parts.put("minecraft:arrow", position(.71, .42, 1.3));
        c.sanitize();
        assertEquals(256, c.itemCounter.parts.size());
        assertPosition(c.itemCounter.partPosition("minecraft:arrow"), .71, .42, 1.3);
    }

    @Test void glassStyleAndShaderParametersRejectNonfiniteAndOutOfRangeValues() {
        ClientConfig c = new ClientConfig();
        c.surfaceStyle = null;
        c.glassBlur = Double.NaN;
        c.glassRefraction = Double.POSITIVE_INFINITY;
        c.sanitize();
        assertEquals("LIQUID_GLASS", c.surfaceStyle);
        assertEquals(6, c.glassBlur);
        assertEquals(3, c.glassRefraction);
        c.surfaceStyle = "INVALID";
        c.glassBlur = 50;
        c.glassRefraction = 80;
        c.sanitize();
        assertEquals("LIQUID_GLASS", c.surfaceStyle);
        assertEquals(16, c.glassBlur);
        assertEquals(10, c.glassRefraction);
        c.surfaceStyle = "MATTE";
        c.glassBlur = -1;
        c.glassRefraction = -1;
        c.sanitize();
        assertEquals("MATTE", c.surfaceStyle);
        assertEquals(0, c.glassBlur);
        assertEquals(0, c.glassRefraction);
    }

    @Test void oldCrosshairConfigLoadsWithoutLossAndPreservesCurrentCrosshairSupport() throws Exception {
        Path directory = temporary.resolve("bloodhelper");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("client.json"), """
                {"schemaVersion":3,"language":"en","crosshair":{"enabled":true,"shape":"DOT","size":8},
                 "armor":{"showNames":true,"position":{"x":0.42,"y":0.61,"scale":1.25}},
                 "music":{"position":{"x":0.7,"y":0.11,"scale":1.4}},
                 "chatTools":{"timestamps":false}}
                """);
        ConfigStore.init(temporary);
        ClientConfig loaded = ConfigStore.get();
        assertEquals("en", loaded.language);
        assertTrue(loaded.armor.showNames);
        assertEquals("GROUPED", loaded.armor.layout);
        assertPosition(loaded.armor.position, .42, .61, 1.25);
        assertPosition(loaded.music.position, .7, .11, 1.4);
        assertFalse(loaded.chatTools.timestamps);
        ConfigStore.save();
        var saved = JsonParser.parseString(Files.readString(directory.resolve("client.json"))).getAsJsonObject();
        assertTrue(saved.has("crosshair"));
        assertEquals("GROUPED", saved.getAsJsonObject("armor").get("layout").getAsString());
        ConfigStore.init(temporary);
        assertPosition(ConfigStore.get().armor.position, .42, .61, 1.25);
        assertFalse(ConfigStore.get().chatTools.timestamps);
    }

    private static ClientConfig.HudPosition position(double x, double y, double scale) {
        var result = new ClientConfig.HudPosition(x, y);
        result.scale = scale;
        return result;
    }

    private static void assertPosition(ClientConfig.HudPosition value, double x, double y, double scale) {
        assertNotNull(value);
        assertEquals(x, value.x);
        assertEquals(y, value.y);
        assertEquals(scale, value.scale);
    }
}
