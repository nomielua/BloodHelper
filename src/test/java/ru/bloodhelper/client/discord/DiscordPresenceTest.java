package ru.bloodhelper.client.discord;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.DiscordPresenceSettings;
import ru.bloodhelper.client.music.MediaSnapshot;
import static org.junit.jupiter.api.Assertions.*;

class DiscordPresenceTest {
    private static final long NOW = 9_000_000_000L;
    private DiscordPresenceSettings settings() {
        var settings = new DiscordPresenceSettings(); settings.enabled = true;
        return settings;
    }
    private MediaSnapshot song(String title, boolean playing, long age) {
        return new MediaSnapshot(title, "Artist", 0, 1000, playing, null, 1, false, "", 0, false, 1, NOW - age);
    }
    private DiscordPresence capture(DiscordPresenceSettings settings, boolean streamer, boolean world, MediaSnapshot song) {
        return DiscordPresence.capture(settings, streamer, world, "1.0", "PlayerOne", "example.test:25565", false, song, NOW, true);
    }
    @Test void playerHeadAndServerBadgeHaveSeparateTooltips() {
        var value = capture(settings(), false, true, null);
        assertEquals("Играет на example.test:25565", value.details());
        assertEquals("PlayerOne · v1.0", value.state());
        assertFalse(value.details().contains("PlayerOne"));
        assertEquals(0, value.json().get("type").getAsInt());
        assertFalse(value.json().has("name"));
        assertEquals("https://mc-heads.net/avatar/PlayerOne/128.png", value.json().getAsJsonObject("assets").get("large_image").getAsString());
        assertEquals("PlayerOne", value.json().getAsJsonObject("assets").get("large_text").getAsString());
        assertEquals("https://api.mcsrvstat.us/icon/example.test%3A25565", value.json().getAsJsonObject("assets").get("small_image").getAsString());
        assertEquals("example.test:25565", value.json().getAsJsonObject("assets").get("small_text").getAsString());
        assertFalse(value.json().has("secrets")); assertFalse(value.json().has("buttons"));
    }
    @Test void disabledAndStreamerNeverProducePayloads() {
        var settings = settings(); settings.showTrack = true;
        var media = song("Private song", true, 0);
        assertNull(capture(settings, true, true, media));
        assertEquals("В главном меню", capture(settings, false, false, media).details());
        settings.enabled = false; assertNull(capture(settings, false, true, media));
        settings.enabled = true; assertNotNull(capture(settings, false, true, media));
    }
    @Test void customModeNeverFallsBackToServerAndNicknameCanBeHidden() {
        var settings = settings(); settings.activityMode = "CUSTOM"; settings.customText = "Building"; settings.showNickname = false;
        var value = capture(settings, false, true, null);
        assertEquals("Building", value.details()); assertEquals("v1.0", value.state());
        settings.customText = ""; value = capture(settings, false, true, null);
        assertEquals("Играет в Minecraft", value.details()); assertTrue(value.json().toString().contains("example.test"));
    }
    @Test void songIsOptInAndOnlyFreshPlayingTitlesAreUsed() {
        var settings = settings(); var media = song("Current song", true, 0);
        assertFalse(capture(settings, false, true, media).state().contains("Current song"));
        settings.showTrack = true;
        assertTrue(capture(settings, false, true, media).state().contains("♫ Current song"));
        for (MediaSnapshot hidden : new MediaSnapshot[]{null, MediaSnapshot.empty(), song("Paused", false, 0),
                song("Stale", true, DiscordPresence.TRACK_MAX_AGE_NANOS + 1), song("Future", true, -1), song("", true, 0)})
            assertEquals("PlayerOne · v1.0", capture(settings, false, true, hidden).state());
    }
    @Test void stoppingOrDisablingSongCannotRetainItInFreshPayload() {
        var settings = settings(); settings.showTrack = true;
        assertTrue(capture(settings, false, true, song("Secret", true, 0)).state().contains("Secret"));
        assertFalse(capture(settings, false, true, song("Secret", false, 0)).json().toString().contains("Secret"));
        settings.showTrack = false;
        assertFalse(capture(settings, false, true, song("Secret", true, 0)).json().toString().contains("Secret"));
    }
    @Test void singleplayerUsesBloodHelperIconAndDoesNotExposeWorldNames() {
        var settings = settings();
        var value = DiscordPresence.capture(settings, false, true, "1.0", "Player", "stale.server", true, null, NOW, true);
        assertEquals("Одиночная игра", value.details());
        assertEquals("Player · v1.0", value.state());
        assertTrue(value.json().has("assets"));
        assertFalse(value.json().toString().contains("stale.server"));
    }
    @Test void longUnicodeContextAndTrackFitRpcByteLimits() {
        var settings = settings(); settings.showTrack = true; settings.activityMode = "CUSTOM"; settings.customText = "🚀".repeat(80);
        var value = capture(settings, false, true, song("🎵".repeat(80), true, 0));
        assertTrue(value.state().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 128);
        assertTrue(value.state().contains("♫ "));
        assertTrue(value.details().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 128);
    }
    @Test void nicknameStaysOnSecondRowEvenWithLongUnicodeVersions() {
        for (boolean russian : new boolean[]{true, false}) {
            var value = DiscordPresence.capture(settings(), false, true, "🚀".repeat(80), "Н".repeat(24),
                    "server", false, null, NOW, russian);
            assertEquals(russian ? "Играет на server" : "Playing on server", value.details());
            assertTrue(value.state().startsWith("Н".repeat(24) + " · v"));
            assertFalse(value.details().contains("Н"));
            assertTrue(value.details().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 128);
        }
    }

    @Test void timestampsUseStableSessionStartAndCanBeHidden() {
        var settings = settings();
        var first = DiscordPresence.capture(settings, false, true, "1.1.1", "Player", "server", false,
                null, NOW, false, 1792230000L);
        var later = DiscordPresence.capture(settings, false, true, "1.1.1", "Player", "server", false,
                null, NOW + 30_000_000_000L, false, 1792230000L);
        assertEquals(first, later, "A normal tick must not reset the session timer or force an RPC update");
        assertEquals(1792230000L, first.json().getAsJsonObject("timestamps").get("start").getAsLong());
        settings.showElapsed = false;
        var hidden = DiscordPresence.capture(settings, false, true, "1.1.1", "Player", "server", false,
                null, NOW, false, 1792230000L);
        assertFalse(hidden.json().has("timestamps"));
        assertFalse(DiscordPresence.capture(settings(), false, true, "1", "", "", false,
                null, NOW, false, -1).json().has("timestamps"));
    }
    @Test void blankServerAndEnglishHaveUsefulDescriptions() {
        assertEquals("Multiplayer", DiscordPresence.capture(settings(), false, true, "1.1.1", "", "", false,
                null, NOW, false).details());
        assertEquals("Singleplayer", DiscordPresence.capture(settings(), false, true, "1.1.1", "", "secret", true,
                null, NOW, false).details());
        var custom = settings(); custom.activityMode = "CUSTOM"; custom.customText = "";
        assertEquals("Playing Minecraft", DiscordPresence.capture(custom, false, true, "1.1.1", "", "secret", false,
                null, NOW, false).details());
    }
    @Test void serverBadgeUsesOnlyCurrentPublicServerAndCannotEscapeTheImageHost() {
        assertEquals("",DiscordPresence.serverIcon("localhost:25565"));assertEquals("",DiscordPresence.serverIcon("192.168.1.2"));assertEquals("",DiscordPresence.serverIcon("[::1]:25565"));
        assertEquals("",DiscordPresence.serverIcon("server/../../admin"));assertEquals("",DiscordPresence.serverIcon("host?token=secret"));
        assertTrue(DiscordPresence.serverIcon("play.example.com:25566").startsWith("https://api.mcsrvstat.us/icon/"));
        var settings=settings();var first=DiscordPresence.capture(settings,false,true,"1.3.2","PlayerOne","one.example.com",false,null,NOW,false);
        var second=DiscordPresence.capture(settings,false,true,"1.3.2","PlayerOne","two.example.com",false,null,NOW,false);
        assertNotEquals(first.json().getAsJsonObject("assets").get("small_image"),second.json().getAsJsonObject("assets").get("small_image"));
        assertFalse(DiscordPresence.capture(settings,false,true,"1.3.2","PlayerOne","secret",true,null,NOW,false).json().getAsJsonObject("assets").has("small_image"));
    }
    @Test void hiddenNicknameNeverLeaksIntoArtworkOrTimer() {
        var settings = settings(); settings.showNickname = false; settings.activityMode = "CUSTOM";
        settings.customText = "Building"; settings.showServerIcon = false;
        var value = DiscordPresence.capture(settings, false, true, "1.1.1", "PrivateNick", "private.server", false,
                null, NOW, false, 1792230000L);
        assertFalse(value.json().toString().contains("PrivateNick"));
        assertFalse(value.json().getAsJsonObject("assets").has("small_image"));
        assertFalse(DiscordPresence.capture(settings, false, true, "1_2", "PrivateNick", "", false, null, NOW, false)
                .json().getAsJsonObject("assets").has("small_image"));
        assertFalse(value.json().toString().contains("private.server"));
        assertEquals("v1.1.1", value.state());
    }
    @Test void numericUidFollowsNicknameBeforeVersionAndTrack() {
        var settings = settings(); settings.showTrack = true;
        var value = DiscordPresence.capture(settings, false, true, "1.3.1", "nomielua", "server", false,
                song("Song", true, 0), NOW, false, 1792230000L, "1");
        assertEquals("nomielua · UID: 1 · v1.3.1 · ♫ Song", value.state());
        assertFalse(value.details().contains("UID"));
        assertFalse(value.imageText().contains("UID"));
    }
    @Test void numericUidRespectsNicknamePrivacyAndStreamerMode() {
        var settings = settings(); settings.showNickname = false;
        var value = DiscordPresence.capture(settings, false, true, "1.3.1", "PrivateNick", "server", false,
                null, NOW, false, 0, "12345");
        assertEquals("v1.3.1", value.state());
        assertFalse(value.json().toString().contains("12345"));
        settings.showNickname = true;
        assertNull(DiscordPresence.capture(settings, true, true, "1.3.1", "PrivateNick", "server", false,
                null, NOW, false, 0, "12345"));
        assertEquals("In the main menu", DiscordPresence.capture(settings, false, false, "1.3.1", "PrivateNick", "server", false,
                null, NOW, false, 0, "12345").details());
        settings.enabled = false;
        assertNull(DiscordPresence.capture(settings, false, true, "1.3.1", "PrivateNick", "server", false,
                null, NOW, false, 0, "12345"));
    }
    @Test void unknownAndNonNumericIdentifiersNeverProduceAnRpcUid() {
        for (String uid : new String[] {null, "", "BH-000004", "0", "01", "-1", "1 ", "1000000000000"}) {
            var value = DiscordPresence.capture(settings(), false, true, "1.3.1", "Player", "server", false,
                    null, NOW, false, 0, uid);
            assertEquals("Player · v1.3.1", value.state());
        }
        var blankNick = DiscordPresence.capture(settings(), false, true, "1.3.1", "", "server", false,
                null, NOW, false, 0, "1");
        assertEquals("v1.3.1", blankNick.state());
    }
    @Test void arrivingPublicUidChangesPresenceWithoutResettingElapsedTime() {
        var settings = settings();
        var before = DiscordPresence.capture(settings, false, true, "1.3.1", "nomielua", "server", false,
                null, NOW, false, 1792230000L, "");
        var after = DiscordPresence.capture(settings, false, true, "1.3.1", "nomielua", "server", false,
                null, NOW, false, 1792230000L, "1");
        assertNotEquals(before, after);
        assertEquals(before.startedAtSeconds(), after.startedAtSeconds());
        assertEquals("nomielua · UID: 1 · v1.3.1", after.state());
    }

    @Test void customTextAndServerBadgeAreIndependentAndMenuNeverRetainsServer() {
        var settings=settings();settings.activityMode="CUSTOM";settings.customText="Building";
        var value=capture(settings,false,true,null);
        assertEquals("Building",value.details());
        assertTrue(value.json().getAsJsonObject("assets").has("small_image"));
        settings.showServerIcon=false;
        assertFalse(capture(settings,false,true,null).json().getAsJsonObject("assets").has("small_image"));
        settings.showServerIcon=true;
        var menu=capture(settings,false,false,null);
        assertEquals("В главном меню",menu.details());
        assertFalse(menu.json().toString().contains("example.test"));
        assertFalse(menu.json().getAsJsonObject("assets").has("small_image"));
    }

}
