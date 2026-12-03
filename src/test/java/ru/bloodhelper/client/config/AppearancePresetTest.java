package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AppearancePresetTest {
    @TempDir Path temporary;
    @Test void pauseVisibilityPersistsAndTransfersWithoutChangingMusicPlayback() throws Exception {
        ConfigStore.init(temporary);
        assertFalse(ConfigStore.get().hideHudInPauseMenu);
        ConfigStore.get().hideHudInPauseMenu = true;
        ConfigStore.save(); ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().hideHudInPauseMenu);
        var receiver = new ClientConfig(); receiver.music.enabled = true;
        var restored = AppearancePreset.decode(AppearancePreset.capture(ConfigStore.get()).encode()).preview(receiver);
        assertTrue(restored.hideHudInPauseMenu); assertTrue(restored.music.enabled);
    }
    @Test void fullGuiChoicePersistsAndSharesWithAppearance() throws Exception {
        ConfigStore.init(temporary); ConfigStore.get().reglassFullGui=false; ConfigStore.get().reglassEnabled=true;
        var appearance=AppearancePreset.capture(ConfigStore.get()); ConfigStore.save(); ConfigStore.init(temporary);
        assertFalse(ConfigStore.get().reglassFullGui); assertTrue(ConfigStore.get().reglassEnabled);
        var target=new ClientConfig(); assertTrue(target.reglassFullGui);
        assertFalse(appearance.preview(target).reglassFullGui);
    }
    @Test void exportedFileContainsOnlyPresentationAndSurvivesRoundTrip() throws Exception {
        var author = new ClientConfig(); author.sanitize();
        author.accent = 0xFF458AFE; author.surfaceStyle = "OUTLINE";
        author.cooldowns.layout = "DETAILED";
        author.music.position.x = .27; author.music.preferredSource = "private-player";
        author.watermark.text = "private-watermark";
        author.quickCommands.slots[0].value = "/tell private_friend hello";
        author.armor.parts.put("head", new ClientConfig.HudPosition(.7, .8));
        author.combatHud.layout.put("music", new CombatHudSettings.Pose(author.music.position, "CENTER", false));
        String json = AppearancePreset.capture(author).encode();
        for (String forbidden : new String[]{"enabled", "preferredSource", "private", "quickCommands", "lyricAdjustments", "entries"})
            assertFalse(json.contains(forbidden), forbidden);
        var receiver = new ClientConfig(); receiver.sanitize();
        receiver.music.enabled = true; receiver.music.preferredSource = "Spotify.exe";
        receiver.watermark.text = "My brand"; receiver.music.lyricOffsetMs = 750;
        var loaded = AppearancePreset.decode(json).preview(receiver);
        assertEquals(author.accent, loaded.accent); assertEquals("OUTLINE", loaded.surfaceStyle);
        assertEquals("DETAILED", loaded.cooldowns.layout); assertFalse(loaded.cooldowns.enabled);
        assertEquals(.27, loaded.music.position.x); assertEquals(.7, loaded.armor.parts.get("head").x);
        assertEquals(.27, loaded.combatHud.layout.get("music").position.x);
        assertTrue(loaded.music.enabled); assertEquals("Spotify.exe", loaded.music.preferredSource);
        assertEquals("My brand", loaded.watermark.text); assertEquals(750, loaded.music.lyricOffsetMs);
    }
    @Test void previewAndCancelNeverMutateLiveConfigOrWriteDisk() throws Exception {
        ConfigStore.init(temporary);
        var live = ConfigStore.get(); live.sanitize();
        String before = new Gson().toJson(live);
        var preset = AppearancePreset.decode(file("\"accent\":-12611329,\"music\":{\"position\":{\"x\":0.8}}"));
        ClientConfig preview = preset.preview(live); preview.music.position.x = .1;
        assertSame(live, ConfigStore.get()); assertEquals(before, new Gson().toJson(live));
        assertFalse(Files.exists(temporary.resolve("bloodhelper/client.json")));
    }
    @Test void hostileNonVisualFieldsCannotChangeModulesCommandsOrMusicSource() throws Exception {
        var current = new ClientConfig(); current.sanitize();
        current.music.preferredSource = "Spotify.exe"; current.cooldowns.enabled = false;
        String before = new Gson().toJson(current.quickCommands);
        var preset = AppearancePreset.decode(file("""
                "accent":-12611329,"menuKey":1,"music":{"enabled":true,"preferredSource":"Wrong.exe","position":{"x":0.9}},
                "cooldowns":{"enabled":true},"quickCommands":{"slots":[{"value":"/bad","label":"bad"}]},
                "combatHud":{"enabled":true,"layout":{"music":{"enabled":true,"position":{"x":0.3}}}}
                """));
        var result = preset.preview(current);
        assertEquals(current.menuKey, result.menuKey); assertFalse(result.cooldowns.enabled);
        assertFalse(result.music.enabled); assertFalse(result.combatHud.enabled);
        assertEquals("Spotify.exe", result.music.preferredSource); assertEquals(before, new Gson().toJson(result.quickCommands));
        assertEquals(.9, result.music.position.x);
    }
    @Test void applyingAndReopeningPreservesUserPreferencesAndCanRestorePreviousAppearance() throws Exception {
        ConfigStore.init(temporary); ConfigStore.get().music.enabled = true;
        ConfigStore.get().music.preferredSource = "YandexMusic.exe";
        var previous = AppearancePreset.capture(ConfigStore.get());
        var theme = AppearancePreset.decode(file("\"surfaceStyle\":\"MATTE\",\"music\":{\"position\":{\"x\":0.7}}"));
        ConfigStore.applyAppearance(theme); ConfigStore.flush(); ConfigStore.init(temporary);
        assertEquals("MATTE", ConfigStore.get().surfaceStyle); assertEquals(.7, ConfigStore.get().music.position.x);
        assertTrue(ConfigStore.get().music.enabled); assertEquals("YandexMusic.exe", ConfigStore.get().music.preferredSource);
        ConfigStore.applyAppearance(previous); ConfigStore.flush();
        assertEquals(.5, ConfigStore.get().music.position.x); assertTrue(ConfigStore.get().music.enabled);
    }
    @Test void fileExportAndImportUseDedicatedDirectory() throws Exception {
        ConfigStore.init(temporary);
        Path exported = ConfigStore.exportAppearance();
        assertEquals(temporary.resolve("bloodhelper/appearance"), exported.getParent());
        assertEquals(java.util.List.of(exported), ConfigStore.appearances());
        assertNotNull(AppearancePreset.read(exported));
    }
    @Test void invalidVersionWholeProfilesNullStructuresAndOversizedFilesAreRejected() throws Exception {
        for (String input : new String[]{"{}", new Gson().toJson(new ClientConfig()), "null", file("\"music\":null"),
                file("\"accent\":{}"), file("\"music\":{\"position\":{\"x\":\"bad\"}}"),
                file("\"accent\":3").replace("\"version\":1", "\"version\":2"), "[".repeat(30) + "]".repeat(30)})
            assertThrows(IOException.class, () -> AppearancePreset.decode(input));
        Path big = temporary.resolve("large.json"); Files.writeString(big, " ".repeat(AppearancePreset.MAX_BYTES + 1));
        assertThrows(IOException.class, () -> AppearancePreset.read(big));
    }
    @Test void extremeVisualValuesAreClampedAndUnknownPositionsDiscarded() throws Exception {
        var preset = AppearancePreset.decode(file("""
                "backgroundAlpha":999,"glassBlur":-100,"music":{"position":{"x":999,"y":-5,"scale":99}},
                "combatHud":{"layout":{"unknown":{"position":{"x":1}}}}
                """));
        var result = preset.preview(new ClientConfig());
        assertEquals(255, result.backgroundAlpha); assertEquals(0, result.glassBlur);
        assertEquals(1, result.music.position.x); assertEquals(0, result.music.position.y);
        assertEquals(ClientConfig.MAX_HUD_SCALE, result.music.position.scale); assertFalse(result.combatHud.layout.containsKey("unknown"));
    }
    private static String file(String body) { return "{\"format\":\"bloodhelper-appearance\",\"version\":1,\"appearance\":{" + body + "}}"; }
}
