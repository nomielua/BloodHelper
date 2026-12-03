package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ModuleDefaultsTest {
    @TempDir Path temporary;
    @Test void modulesKeepTheirEstablishedDefaultsInAFreshConfiguration() {
        ClientConfig c = new ClientConfig(); c.sanitize();
        boolean[] defaults=new boolean[14];defaults[13]=true;assertArrayEquals(defaults,enabled(c));
        assertTrue(c.hudAboveChat); assertTrue(c.hudDetails);
    }
    @Test void existingEnabledChoicesSurviveLoadingSavingAndProfiles() throws Exception {
        Path dir=temporary.resolve("bloodhelper"); Files.createDirectories(dir);
        Files.writeString(dir.resolve("client.json"), """
            {"schemaVersion":4,"accent":-15584170,
              "cooldowns":{"enabled":true},"pvp":{"enabled":false},"music":{"enabled":true},
              "armor":{"enabled":true},"itemCounter":{"enabled":false},"notifications":{"enabled":true},
              "performance":{"enabled":true},"session":{"enabled":false},"effects":{"enabled":true},
              "deathRecap":{"enabled":true},"chatTools":{"enabled":true}}
            """);
        boolean[] expected={true,false,true,true,false,true,true,false,true,true,true,false,false,true};
        ConfigStore.init(temporary); assertArrayEquals(expected, enabled(ConfigStore.get()));
        ConfigStore.save(); ConfigStore.init(temporary); assertArrayEquals(expected, enabled(ConfigStore.get()));
        ConfigStore.saveProfile("Existing"); ConfigStore.get().music.enabled=false;
        assertTrue(ConfigStore.loadProfile("Existing")); assertArrayEquals(expected, enabled(ConfigStore.get()));
        assertEquals(0xFF123456, ConfigStore.get().accent);
    }
    @Test void sharedHudOptionsRemainIndependentAndSurviveDiskRoundTrip() {
        ConfigStore.init(temporary);
        ConfigStore.get().hudAboveChat=false; ConfigStore.get().hudDetails=false;
        ConfigStore.get().background=true; ConfigStore.save(); ConfigStore.init(temporary);
        assertFalse(ConfigStore.get().hudAboveChat); assertFalse(ConfigStore.get().hudDetails);
        assertTrue(ConfigStore.get().background);
    }
    @Test void nullOrMissingModulesUseDisabledDefaultsWithoutChangingPresentModules() {
        ClientConfig c=new ClientConfig();c.music.enabled=true;c.armor=null;c.cooldowns=null;c.effects=null;c.chatTools=null;c.opponentCooldowns=null;c.legendarySounds=null;c.resourcePack=null;
        c.sanitize(); assertTrue(c.music.enabled);assertFalse(c.armor.enabled);assertFalse(c.cooldowns.enabled);
        assertFalse(c.effects.enabled);assertFalse(c.chatTools.enabled);assertFalse(c.opponentCooldowns.enabled);assertFalse(c.legendarySounds.enabled);assertTrue(c.resourcePack.enabled);
    }
    private static boolean[] enabled(ClientConfig c) {
        return new boolean[]{c.cooldowns.enabled,c.pvp.enabled,c.music.enabled,c.armor.enabled,c.itemCounter.enabled,
                c.notifications.enabled,c.performance.enabled,c.session.enabled,c.effects.enabled,c.deathRecap.enabled,c.chatTools.enabled,c.opponentCooldowns.enabled,c.legendarySounds.enabled,c.resourcePack.enabled};
    }
}
