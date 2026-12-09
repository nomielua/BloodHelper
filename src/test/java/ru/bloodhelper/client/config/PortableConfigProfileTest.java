package ru.bloodhelper.client.config;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PortableConfigProfileTest {
    @TempDir Path temp;
    @Test void customCrosshairSurvivesSharingAndRemainsIndependentOfLocalPolicy() throws Exception {
        ClientConfig source = new ClientConfig();
        source.crosshair.enabled = true; source.crosshair.mode = "CUSTOM";
        source.crosshair.pixels[0] = 1; source.crosshair.pixels[30] = 1 << 30;
        source.crosshair.colorMode = "DYNAMIC"; source.crosshair.enemyColor = 0xFFAB1234;
        source.crosshair.scale = 1.75; source.crosshair.outline = 2;
        ClientConfig recipient = new ClientConfig(); recipient.serverSafeMode = true;
        ClientConfig result = PortableConfigProfile.decode(PortableConfigProfile.capture("Crosshair", source).encode()).preview(recipient);
        assertTrue(result.crosshair.enabled); assertTrue(result.serverSafeMode);
        assertEquals("CUSTOM", result.crosshair.mode); assertEquals("DYNAMIC", result.crosshair.colorMode);
        assertArrayEquals(source.crosshair.pixels, result.crosshair.pixels);
        assertEquals(0xFFAB1234, result.crosshair.enemyColor); assertEquals(1.75, result.crosshair.scale);
        assertEquals(2, result.crosshair.outline);
        result.crosshair.pixels[0] = 0;
        assertEquals(1, source.crosshair.pixels[0]);
    }
    @Test void sharedConfigCarriesModuleHudAndVisualSettings() throws Exception {
        ClientConfig source = new ClientConfig();
        source.accent = 0xFF7A2255; source.surfaceStyle = "OUTLINE"; source.music.enabled = true;
        source.music.position.x = .72; source.armor.warnPercent = 37; source.quickCommands.enabled = true;
        source.zoom.enabled = true; source.cooldowns.enabled = true;
        source.aspectRatio.enabled = true; source.aspectRatio.preset = "5:4";
        source.motionBlur.enabled = true; source.motionBlur.strength = .61;
        PortableConfigProfile portable = PortableConfigProfile.decode(PortableConfigProfile.capture("PvP 4_3", source).encode());
        ClientConfig result = portable.preview(new ClientConfig());
        assertEquals("PvP 4_3", portable.name()); assertEquals(0xFF7A2255, result.accent);
        assertEquals("OUTLINE", result.surfaceStyle); assertTrue(result.music.enabled);
        assertEquals(.72, result.music.position.x); assertEquals(37, result.armor.warnPercent);
        assertTrue(result.zoom.enabled); assertTrue(result.quickCommands.enabled); assertTrue(result.cooldowns.enabled);
        assertTrue(result.aspectRatio.enabled); assertEquals("5:4", result.aspectRatio.preset);
        assertTrue(result.motionBlur.enabled); assertEquals(.61, result.motionBlur.strength);
    }
    @Test void exportedDataExcludesPrivateContentAndImportKeepsRecipientsContent() throws Exception {
        ClientConfig author = personal("author-secret"); author.serverSafeMode = false;
        ClientConfig recipient = personal("recipient-secret"); recipient.serverSafeMode = true;
        author.accent = 0xFF123456;
        String json = PortableConfigProfile.capture("Share", author).encode();
        assertFalse(json.contains("author-secret")); assertFalse(json.contains("serverSafeMode"));
        assertFalse(json.contains("preferredSource")); assertFalse(json.contains("lyricAdjustments"));
        ClientConfig merged = PortableConfigProfile.decode(json).preview(recipient);
        assertEquals(0xFF123456, merged.accent); assertTrue(merged.serverSafeMode);
        assertEquals("recipient-secret", merged.waypoints.entries.getFirst().name);
        assertEquals("recipient-secret", merged.music.preferredSource);
        assertEquals(100, merged.music.lyricAdjustments.offset("recipient-secret"));
        assertEquals("recipient-secret", merged.quickCommands.slots[0].value);
        assertEquals("recipient-secret", merged.discordPresence.customText);
        assertNotSame(recipient.waypoints.entries, merged.waypoints.entries);
    }
    @Test void evenManuallyInsertedPersonalFieldsCannotOverrideLocalData() throws Exception {
        var root = JsonParser.parseString(PortableConfigProfile.capture("Share", new ClientConfig()).encode()).getAsJsonObject();
        var settings = root.getAsJsonObject("settings");
        settings.addProperty("serverSafeMode", false);
        settings.getAsJsonObject("music").addProperty("preferredSource", "unwanted");
        settings.getAsJsonObject("waypoints").add("entries", JsonParser.parseString("[]"));
        ClientConfig local = personal("my-data"); local.serverSafeMode = true;
        ClientConfig result = PortableConfigProfile.decode(root.toString()).preview(local);
        assertTrue(result.serverSafeMode); assertEquals("my-data", result.music.preferredSource);
        assertEquals(1, result.waypoints.entries.size());
    }
    @Test void unknownFieldsNeverReappearOnExport() throws Exception {
        var root = JsonParser.parseString(PortableConfigProfile.capture("One", new ClientConfig()).encode()).getAsJsonObject();
        root.getAsJsonObject("settings").addProperty("accountToken", "secret");
        root.getAsJsonObject("settings").getAsJsonObject("music").addProperty("accountToken", "secret");
        root.getAsJsonObject("settings").addProperty("betterNameVisibility", "retired");
        String exported = PortableConfigProfile.decode(root.toString()).encode();
        assertFalse(exported.contains("secret"));
        assertFalse(exported.contains("betterNameVisibility"));
    }
    @Test void rejectsUnsupportedFormatVersionEmptyAndMalformedSettings() {
        for (String json : new String[]{"{}", "null", "{broken", "[]",
                "{\"format\":\"bloodhelper-config\",\"version\":2,\"name\":\"One\",\"settings\":{\"accent\":1}}",
                "{\"format\":\"bloodhelper-config\",\"version\":1,\"name\":\"One\",\"settings\":{}}",
                "{\"format\":\"bloodhelper-config\",\"version\":1,\"name\":\"One\",\"settings\":{\"music\":[]}}",
                "{\"format\":\"bloodhelper-config\",\"version\":1,\"name\":\"One\",\"settings\":{\"schemaVersion\":9999}}"})
            assertThrows(IOException.class, () -> PortableConfigProfile.decode(json), json);
    }
    @Test void refusesNullAndCoercedNestedTypes() {
        for (String settings : new String[]{"{\"music\":null}", "{\"music\":{\"enabled\":\"true\"}}",
                "{\"music\":{\"position\":null}}", "{\"armor\":{\"warnPercent\":2.5}}",
                "{\"itemCounter\":{\"items\":[null]}}"}) {
            String json = "{\"format\":\"bloodhelper-config\",\"version\":1,\"name\":\"One\",\"settings\":" + settings + "}";
            assertThrows(IOException.class, () -> PortableConfigProfile.decode(json));
        }
    }
    @Test void rejectsOversizedAndDeepInputsBeforeParsing() throws Exception {
        assertThrows(IOException.class, () -> PortableConfigProfile.decode(" ".repeat(PortableConfigProfile.MAX_BYTES + 1)));
        assertThrows(IOException.class, () -> PortableConfigProfile.decode("[".repeat(25) + "]".repeat(25)));
        Path path = temp.resolve("large.json"); Files.writeString(path, "x".repeat(PortableConfigProfile.MAX_BYTES + 1));
        assertThrows(IOException.class, () -> PortableConfigProfile.read(path));
    }
    @Test void invalidNamesCannotBecomeFilePaths() {
        for (String name : new String[]{"", "../evil", "/tmp/evil", "C:\\evil", "a/b", "CON", "AUX", "LPT1", "a".repeat(41)})
            assertThrows(IllegalArgumentException.class, () -> PortableConfigProfile.capture(name, new ClientConfig()), name);
        assertEquals("Мой конфиг", PortableConfigProfile.validName(" Мой конфиг "));
    }
    static ClientConfig personal(String secret) {
        ClientConfig config = new ClientConfig();
        var waypoint = new WaypointSettings.Entry(); waypoint.name = secret; waypoint.scope = "local:" + "a".repeat(64);
        config.waypoints.entries.add(waypoint);
        config.music.preferredSource = secret; config.music.lyricAdjustments.setOffset(secret, 100);
        config.quickCommands.slots[0] = new QuickCommandsSettings.Slot(secret, secret);
        config.discordPresence.customText = secret;
        return config;
    }
}
