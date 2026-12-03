package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ThemePresetTest {
    private static final Gson GSON = new Gson();
    private static final Set<String> PALETTE_FIELDS = Set.of("accent", "themeMode", "surfaceStyle", "background",
            "backgroundColor", "backgroundAlpha", "glassBlur", "glassRefraction", "textShadow");
    @TempDir Path temporary;

    @Test void everyThemeIsAPortableSparseAppearanceWithNoPositionsOrEnabledModules() throws Exception {
        for (ThemePreset theme : ThemePreset.values()) {
            JsonObject fields = JsonParser.parseString(theme.appearance().encode()).getAsJsonObject().getAsJsonObject("appearance");
            assertEquals(PALETTE_FIELDS, fields.keySet(), theme.name());
            assertEquals(theme.appearance().encode(), AppearancePreset.decode(theme.appearance().encode()).encode());
        }
    }

    @Test void allThemesPreserveEverythingOutsideTheirPalette() {
        ClientConfig current = personalConfig();
        JsonObject before = GSON.toJsonTree(current).getAsJsonObject();
        for (ThemePreset theme : ThemePreset.values()) {
            ClientConfig candidate = theme.preview(current);
            JsonObject after = GSON.toJsonTree(candidate).getAsJsonObject();
            for (String field : before.keySet()) {
                if (!PALETTE_FIELDS.contains(field)) assertEquals(before.get(field), after.get(field), theme + ": " + field);
            }
            assertEquals(before, GSON.toJsonTree(current));
            assertNotSame(current.music, candidate.music);
            assertNotSame(current.music.position, candidate.music.position);
            assertNotSame(current.combatHud.layout, candidate.combatHud.layout);
        }
    }

    @Test void browsingAndDiscardingCandidatesDoesNotChangeLiveConfigOrWriteFiles() {
        ConfigStore.init(temporary);
        String before = GSON.toJson(ConfigStore.get());
        for (ThemePreset theme : ThemePreset.values()) {
            ClientConfig candidate = theme.preview(ConfigStore.get());
            candidate.music.position.x = .01;
            candidate.quickCommands.slots[0].value = "/candidate-only";
        }
        assertEquals(before, GSON.toJson(ConfigStore.get()));
        assertFalse(Files.exists(temporary.resolve("bloodhelper/client.json")));
    }

    @Test void applyingUsesLatestPersonalSettingsAndSurvivesReload() {
        ConfigStore.init(temporary);
        ThemePreset.FROST.preview(ConfigStore.get());
        // Settings modified after opening the gallery must not be overwritten by its candidate.
        ConfigStore.get().music.enabled = true;
        ConfigStore.get().music.position.x = .71;
        ConfigStore.get().music.preferredSource = "MyPlayer.exe";
        ConfigStore.get().watermark.text = "My watermark";
        ConfigStore.get().quickCommands.slots[0].value = "/tell friend hello";
        ConfigStore.applyAppearance(ThemePreset.FROST.appearance());
        ConfigStore.flush(); ConfigStore.init(temporary);
        ClientConfig loaded = ConfigStore.get();
        assertEquals("LIGHT", loaded.themeMode);
        assertEquals(0xFF2385AD, loaded.accent);
        assertEquals("LIQUID_GLASS", loaded.surfaceStyle);
        assertTrue(loaded.music.enabled);
        assertEquals(.71, loaded.music.position.x);
        assertEquals("MyPlayer.exe", loaded.music.preferredSource);
        assertEquals("My watermark", loaded.watermark.text);
        assertEquals("/tell friend hello", loaded.quickCommands.slots[0].value);
    }

    private static ClientConfig personalConfig() {
        var c = new ClientConfig(); c.sanitize();
        c.music.enabled = true; c.music.position.x = .71; c.music.position.scale = 1.3;
        c.music.preferredSource = "MyPlayer.exe"; c.music.lyricOffsetMs = 750;
        c.watermark.text = "My watermark";
        c.quickCommands.slots[0].value = "/tell friend hello";
        c.cooldowns.enabled = true; c.cooldowns.layout = "DETAILED";
        c.armor.parts.put("head", new ClientConfig.HudPosition(.76, .44));
        c.combatHud.layout.put("music", new CombatHudSettings.Pose(c.music.position, "CENTER", false));
        c.animations = false; c.hudDetails = false; c.hudAutoReadability = false;
        c.sanitize(); return c;
    }
}
