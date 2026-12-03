package ru.bloodhelper.client.config;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ConfigProfileLibraryTest {
    @TempDir Path temporary;
    @org.junit.jupiter.api.AfterEach void flushPendingWritesBeforeTempCleanup() { ConfigStore.flush(); }
    @Test void switchingSavesOutgoingChangesAndRestoresSelectionAfterRestart() throws Exception {
        ConfigStore.init(temporary);
        ConfigStore.get().accent = 0xFF112233; ConfigStore.createProfile("First");
        ConfigStore.get().accent = 0xFF334455; ConfigStore.createProfile("Second");
        ConfigStore.get().accent = 0xFF778899;
        ConfigStore.switchProfile("First"); assertEquals(0xFF334455, ConfigStore.get().accent);
        ConfigStore.switchProfile("Second"); assertEquals(0xFF778899, ConfigStore.get().accent);
        ConfigStore.init(temporary); assertEquals("Second", ConfigStore.activeProfile());
        assertEquals(0xFF778899, ConfigStore.get().accent);
    }
    @Test void createNeverOverwritesAnExistingNameEvenWithDifferentCase() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("First");
        assertThrows(FileAlreadyExistsException.class, () -> ConfigStore.createProfile("first"));
        assertEquals(java.util.List.of("First"), ConfigStore.profiles());
    }
    @Test void importingSeveralConfigsAddsUniqueNamesAndDoesNotChangeActiveSettings() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("PvP");
        ConfigStore.get().accent = 0xFF987654;
        ClientConfig shared = new ClientConfig(); shared.accent = 0xFF111111;
        Path source = temporary.resolve("friend.json"); Files.writeString(source, PortableConfigProfile.capture("PvP", shared).encode());
        assertEquals("PvP 2", ConfigStore.importProfile(source));
        assertEquals("PvP 3", ConfigStore.importProfile(source));
        assertEquals("PvP", ConfigStore.activeProfile()); assertEquals(0xFF987654, ConfigStore.get().accent);
        ConfigStore.switchProfile("PvP 2"); assertEquals(0xFF111111, ConfigStore.get().accent);
        ConfigStore.switchProfile("PvP"); assertEquals(0xFF987654, ConfigStore.get().accent);
    }
    @Test void failedImportAndFailedSwitchLeaveLiveObjectAndSelectionUntouched() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("Working");
        ClientConfig before = ConfigStore.get();
        Path bad = temporary.resolve("bad.json"); Files.writeString(bad, "{broken");
        assertThrows(IOException.class, () -> ConfigStore.importProfile(bad));
        assertThrows(IOException.class, () -> ConfigStore.switchProfile("Missing"));
        assertSame(before, ConfigStore.get()); assertEquals("Working", ConfigStore.activeProfile());
        assertEquals(java.util.List.of("Working"), ConfigStore.profiles());
    }
    @Test void firstSwitchKeepsUnnamedSettingsAsARecoverableProfile() throws Exception {
        ConfigStore.init(temporary); ConfigStore.get().accent = 0xFF665544;
        Path source = temporary.resolve("friend.json");
        Files.writeString(source, PortableConfigProfile.capture("Friend", new ClientConfig()).encode());
        ConfigStore.importProfile(source); ConfigStore.switchProfile("Friend");
        assertTrue(ConfigStore.profiles().contains("My settings"));
        ConfigStore.switchProfile("My settings"); assertEquals(0xFF665544, ConfigStore.get().accent);
    }
    @Test void switchKeepsCurrentPersonalContentEvenForLegacyProfile() throws Exception {
        ConfigStore.init(temporary);
        ConfigStore.get().music.preferredSource = "old-source"; ConfigStore.saveProfile("Legacy");
        ConfigStore.get().music.preferredSource = "my-source"; ConfigStore.get().serverSafeMode = true;
        ConfigStore.switchProfile("Legacy");
        assertEquals("my-source", ConfigStore.get().music.preferredSource); assertTrue(ConfigStore.get().serverSafeMode);
    }
    @Test void renameAndDeleteKeepLiveSettingsAndPreventCollisions() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("First"); ConfigStore.createProfile("Second");
        assertThrows(FileAlreadyExistsException.class, () -> ConfigStore.renameProfile("First", "second"));
        ConfigStore.renameProfile("Second", "Renamed"); assertEquals("Renamed", ConfigStore.activeProfile());
        assertFalse(ConfigStore.profiles().contains("Second"));
        ClientConfig live = ConfigStore.get(); assertTrue(ConfigStore.deleteProfile("Renamed"));
        assertSame(live, ConfigStore.get()); assertEquals("", ConfigStore.activeProfile());
    }
    @Test void exportIncludesLatestActiveEditsButNeverPersonalContentOrReplacesOldExport() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("First");
        ConfigStore.get().music.preferredSource = "private-source"; ConfigStore.get().accent = 0xFF998877;
        Path first = ConfigStore.exportProfile("First"), second = ConfigStore.exportProfile("First");
        assertNotEquals(first, second); assertTrue(Files.exists(first)); assertTrue(Files.exists(second));
        assertFalse(Files.readString(first).contains("private-source"));
        assertEquals(0xFF998877, PortableConfigProfile.read(first).preview(new ClientConfig()).accent);
    }
    @Test void asyncSaveAfterSwitchCannotSkipAValueMatchingThePreviousDiskSnapshot() throws Exception {
        ConfigStore.init(temporary); ConfigStore.createProfile("One");
        ConfigStore.get().accent = 0xFF112233; ConfigStore.save();
        Path source = temporary.resolve("friend.json");
        Files.writeString(source, PortableConfigProfile.capture("Friend", new ClientConfig()).encode());
        ConfigStore.importProfile(source); ConfigStore.switchProfile("Friend");
        // Reuse the exact pre-switch object to exercise the writer's immutable deduplication cache.
        ConfigStore.get().accent = 0xFF112233; ConfigStore.save();
        ConfigStore.init(temporary); assertEquals(0xFF112233, ConfigStore.get().accent);
    }
    @Test void importingDoesNotLeakPathNamesFromAnUntrustedDocument() throws Exception {
        ConfigStore.init(temporary);
        Path source = temporary.resolve("evil.json");
        Files.writeString(source, PortableConfigProfile.capture("Safe", new ClientConfig()).encode().replace("\"Safe\"", "\"../escape\""));
        assertThrows(IOException.class, () -> ConfigStore.importProfile(source));
        assertFalse(Files.exists(temporary.resolve("bloodhelper/escape.json"))); assertTrue(ConfigStore.profiles().isEmpty());
    }
}
