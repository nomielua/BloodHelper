package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiscordPresenceSettingsTest {
    @Test void defaultsEnablePresenceWithoutObservingMusic() {
        var settings = new DiscordPresenceSettings();
        assertTrue(settings.enabled); assertFalse(settings.showTrack);
        assertEquals("SERVER", settings.activityMode);
    }
    @Test void missingOrNullConfigsUseDefaultPresence() {
        for (String json : new String[]{"{}", "{\"discordPresence\":null}"}) {
            var config = new Gson().fromJson(json, ClientConfig.class); config.sanitize();
            assertNotNull(config.discordPresence); assertTrue(config.discordPresence.enabled);
        }
    }
    @Test void explicitlyDisabledPresenceRemainsDisabled() {
        var config = new Gson().fromJson("{\"discordPresence\":{\"enabled\":false}}", ClientConfig.class);
        config.sanitize(); assertFalse(config.discordPresence.enabled);
    }
    @Test void oldApplicationAndArtworkFieldsAreIgnoredWhilePreferencesSurvive() {
        Gson gson = new Gson();
        for (String id : new String[]{"", "123456789012345678", "invalid"}) {
            var settings = gson.fromJson("{\"applicationId\":\"" + id
                    + "\",\"imageKey\":\"old-art\",\"enabled\":true,\"activityMode\":\"CUSTOM\","
                    + "\"customText\":\"Building\",\"showNickname\":false,\"showTrack\":true}", DiscordPresenceSettings.class);
            settings.sanitize();
            assertTrue(settings.enabled); assertTrue(settings.showTrack); assertFalse(settings.showNickname);
            assertEquals("CUSTOM", settings.activityMode); assertEquals("Building", settings.customText);
            assertFalse(gson.toJson(settings).contains("applicationId"));
            assertFalse(gson.toJson(settings).contains("imageKey"));
        }
    }
    @Test void missingTextAndModeHaveSafeDefaults() {
        var settings = new DiscordPresenceSettings();
        settings.enabled = true; settings.customText = null; settings.activityMode = null;
        settings.sanitize();
        assertEquals("", settings.customText); assertEquals("SERVER", settings.activityMode);
        assertTrue(settings.enabled);
    }
    @Test void unicodeLimitsStripFormattingAndPreserveCodepoints() {
        String text = DiscordPresenceSettings.text("\u00a7aПривет\n\u202e😀😀", 18);
        assertEquals("Привет😀", text);
        assertTrue(text.getBytes(StandardCharsets.UTF_8).length <= 18);
        assertEquals("", DiscordPresenceSettings.text("😀", 3));
        assertEquals("ok", DiscordPresenceSettings.text("\ud800ok", 8));
    }
    @Test void settingsRoundTripWithoutApplicationOrSecretFields() {
        var settings = new DiscordPresenceSettings(); settings.enabled = true;
        settings.activityMode = "CUSTOM"; settings.customText = "Играю";
        settings.showNickname = false; settings.showTrack = true; settings.sanitize();
        Gson gson = new Gson(); String json = gson.toJson(settings);
        var read = gson.fromJson(json, DiscordPresenceSettings.class); read.sanitize();
        assertEquals("CUSTOM", read.activityMode); assertEquals("Играю", read.customText);
        assertTrue(read.showTrack); assertFalse(read.showNickname);
        assertFalse(json.contains("applicationId")); assertFalse(json.contains("imageKey"));
        assertFalse(json.contains("token")); assertFalse(json.contains("secret"));
    }
}
