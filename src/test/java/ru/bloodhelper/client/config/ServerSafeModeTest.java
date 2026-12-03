package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ServerSafeModeTest {
    @TempDir Path temporary;

    @Test void flagIsOptInAndDoesNotEraseModulePreferences() {
        var c = new ClientConfig();
        assertFalse(c.serverSafeMode);
        c.legendaryVisuals.enabled = true; c.opponentCooldowns.enabled = true; c.betterNameVisibility.enabled = true;
        c.serverSafeMode = true; c.sanitize();
        assertFalse(c.legendaryVisualsEnabled()); assertFalse(c.opponentCooldownsEnabled());
        assertFalse(c.serverAllowsModule("legendaryVisuals")); assertFalse(c.serverAllowsModule("opponentCooldowns"));
        assertFalse(c.serverAllowsModule("betterNameVisibility")); assertFalse(c.betterNameVisibilityEnabled());
        assertTrue(c.legendaryVisuals.enabled); assertTrue(c.opponentCooldowns.enabled);
        c.serverSafeMode = false;
        assertTrue(c.legendaryVisualsEnabled()); assertTrue(c.opponentCooldownsEnabled());
    }
    @Test void personalHudAndPurelyVisualOptimizerRemainAvailable() {
        var c = new ClientConfig(); c.serverSafeMode = true;
        for (String id : new String[]{"armor","itemCounter","music","optimizer","slotLocks","dropGuard","waypoints"})
            assertTrue(c.serverAllowsModule(id),id);
    }
    @Test void oldConfigAddsDisabledFlagsAndRepairsMissingOptimizer() throws Exception {
        Path dir = temporary.resolve("bloodhelper"); Files.createDirectories(dir);
        Files.writeString(dir.resolve("client.json"),"{\"optimizer\":null,\"music\":{\"enabled\":true}}");
        ConfigStore.init(temporary);
        assertFalse(ConfigStore.get().serverSafeMode);
        assertFalse(ConfigStore.get().optimizer.enabled);
        assertTrue(ConfigStore.get().music.enabled);
    }
    @Test void oldProfileCannotTurnOffGlobalSafeMode() throws Exception {
        ConfigStore.init(temporary);
        ConfigStore.get().legendaryVisuals.enabled = true;
        ConfigStore.saveProfile("Before");
        ConfigStore.get().serverSafeMode = true;
        assertTrue(ConfigStore.loadProfile("Before"));
        assertTrue(ConfigStore.get().serverSafeMode);
        assertFalse(ConfigStore.get().legendaryVisualsEnabled());
        ConfigStore.init(temporary);
        assertTrue(ConfigStore.get().serverSafeMode);
    }
    @Test void profileCannotUnexpectedlyEnableGlobalSafeModeEither() throws Exception {
        ConfigStore.init(temporary);
        ConfigStore.get().serverSafeMode = true; ConfigStore.saveProfile("Safe");
        ConfigStore.get().serverSafeMode = false;
        assertTrue(ConfigStore.loadProfile("Safe"));
        assertFalse(ConfigStore.get().serverSafeMode);
    }
}
