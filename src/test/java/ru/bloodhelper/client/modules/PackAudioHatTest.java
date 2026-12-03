package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.config.ClientConfig;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class PackAudioHatTest {
    @Test void allEffectsUseExactDistinctEventsAndGlobalModeIgnoresIndividualOverrides() {
        var p = new ClientConfig.LegendarySoundSettings(); p.enabled = true; p.killEffectsVolume = .3;
        p.killEffects.put("anvil", 0d);
        var gains = LegendarySoundVolume.prepare(p); var ids = new HashSet<String>();
        assertEquals(63, KillEffectSoundCatalog.entries().size());
        for (var effect : KillEffectSoundCatalog.entries()) {
            assertTrue(ids.add(effect.event())); assertFalse(effect.ru().isBlank()); assertFalse(effect.en().isBlank());
            assertEquals(.3f, gains.multiplier(Identifier.parse(effect.event())));
        }
        assertEquals(1, gains.multiplier(Identifier.parse("blooddonate:custom.unknown")));
        assertEquals(1, gains.multiplier(Identifier.parse("minecraft:entity.player.hurt")));
        assertEquals(1, gains.multiplier(Identifier.parse("bloodstone:rail_gun.shot")));
    }
    @Test void selectiveModeChangesOnlyChosenEffectsAndOffRestoresEverything() {
        var p = new ClientConfig.LegendarySoundSettings(); p.enabled = true;
        p.killEffectsMode = "SELECTED"; p.killEffectsVolume = 1; p.killEffects.put("anvil", .25);
        var before = LegendarySoundVolume.prepare(p);
        assertEquals(.25f, before.multiplier(Identifier.parse("blooddonate:custom.anvil")));
        assertEquals(1, before.multiplier(Identifier.parse("blooddonate:custom.portal")));
        p.minecraftVolume = .4;
        assertEquals(.1f, LegendarySoundVolume.prepare(p).multiplier(Identifier.parse("blooddonate:custom.anvil")), .00001f);
        p.killEffects.put("anvil", 0d);
        assertEquals(.25f, before.multiplier(Identifier.parse("blooddonate:custom.anvil")));
        p.enabled = false; assertFalse(LegendarySoundVolume.prepare(p).active());
    }
    @Test void individualEffectsStillObeyTheMasterLevelIncludingUnsetEffects() {
        var p = new ClientConfig.LegendarySoundSettings(); p.enabled = true;
        p.killEffectsMode = "SELECTED"; p.killEffectsVolume = .2; p.killEffects.put("anvil", .5);
        var gains = LegendarySoundVolume.prepare(p);
        assertEquals(.1f, gains.multiplier(Identifier.parse("blooddonate:custom.anvil")), .000001f);
        assertEquals(.2f, gains.multiplier(Identifier.parse("blooddonate:custom.portal")), .000001f);
        p.killEffectsVolume = 0;
        for (var effect : KillEffectSoundCatalog.entries()) for (String event : effect.events())
            assertEquals(0, LegendarySoundVolume.prepare(p).multiplier(Identifier.parse(event)), event);
    }
    @Test void defaultsAndMalformedProfilesAreSafe() {
        var c = new ClientConfig(); assertFalse(c.legendarySounds.enabled);
        c.legendarySounds.killEffectsVolume = Double.NaN;
        c.legendarySounds.killEffectsMode = "bogus"; c.legendarySounds.killEffects.put("anvil", -10d);
        c.legendarySounds.killEffects.put("../bad", 0d); c.legendarySounds.killEffects.put("portal", Double.POSITIVE_INFINITY);
        c.sanitize();
        assertEquals(1, c.legendarySounds.killEffectsVolume);
        assertEquals("ALL", c.legendarySounds.killEffectsMode); assertEquals(2, c.legendarySounds.killEffects.size());
        assertEquals(0, c.legendarySounds.killEffectVolume("anvil")); assertEquals(1, c.legendarySounds.killEffectVolume("portal"));
    }
}
