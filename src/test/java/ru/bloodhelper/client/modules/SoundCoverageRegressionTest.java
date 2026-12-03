package ru.bloodhelper.client.modules;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;
import static org.junit.jupiter.api.Assertions.*;

class SoundCoverageRegressionTest {
    private static Identifier id(String s) { return Identifier.parse(s); }
    private static ClientConfig.LegendarySoundSettings settings() {
        var p = new ClientConfig.LegendarySoundSettings(); p.enabled = true; return p;
    }
    @Test void mutingUfosAlsoMutesTheLegacyEngineAndLaser() {
        var p = settings(); p.killEffectsMode = "SELECTED";
        p.killEffects.put("big_ufo", 0d); p.killEffects.put("mini_ufo", 0d);
        var s = LegendarySoundVolume.prepare(p);
        for (String event : new String[]{"blooddonate:custom.big_ufo", "blooddonate:custom.mini_ufo", "minecraft:custom.ufo", "minecraft:custom.ufo_laser"})
            assertEquals(0, s.multiplier(id(event)), event);
        assertEquals(1, s.multiplier(id("blooddonate:custom.portal")));
    }
    @Test void sharedUfoSoundsUseTheLowerSettingInEitherOrder() {
        var p = settings(); p.killEffectsMode = "SELECTED";
        p.killEffects.put("big_ufo", .15); p.killEffects.put("mini_ufo", .8);
        assertEquals(.15f, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:custom.ufo")));
        p.killEffects.put("big_ufo", .8); p.killEffects.put("mini_ufo", .15);
        assertEquals(.15f, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:custom.ufo_laser")));
    }
    @Test void legacyKillStagesFollowTheirOwnEffectAndTheMaster() {
        var p = settings(); p.killEffectsMode = "SELECTED"; p.killEffectsVolume = .5;
        p.killEffects.put("ragdoll", .4); p.killEffects.put("portal", 0d);
        var s = LegendarySoundVolume.prepare(p);
        for (String event : new String[]{"minecraft:custom.body_hit", "minecraft:custom.squish"})
            assertEquals(.2f, s.multiplier(id(event)));
        assertEquals(0, s.multiplier(id("minecraft:custom.portal")));
        assertEquals(.5f, s.multiplier(id("minecraft:custom.heaven")));
        assertEquals(1, s.multiplier(id("minecraft:custom.helicopter")));
        assertEquals(1, s.multiplier(id("minecraft:entity.player.hurt")));
    }
    @Test void sculkCrossbowCoversExplosionSonicSculkAndCrossbowStages() {
        var p = settings(); p.volume = .4;
        for (String stage : new String[]{"explosion", "sonic", "infection", "crossbow"}) p.abilities.put("sculk." + stage, .25);
        var s = LegendarySoundVolume.prepare(p);
        for (String event : new String[]{"entity.warden.sonic_boom", "entity.warden.sonic_charge", "block.sculk_shrieker.shriek", "block.sculk_catalyst.bloom", "block.sculk.spread", "item.crossbow.shoot", "item.crossbow.loading_start", "item.crossbow.loading_middle", "item.crossbow.loading_end", "item.crossbow.quick_charge_1", "item.crossbow.quick_charge_2", "item.crossbow.quick_charge_3"})
            assertEquals(.1f, s.multiplier(id("minecraft:" + event)), .000001f, event);
        assertEquals(1, s.multiplier(id("minecraft:entity.player.hurt")));
        assertEquals(1, s.multiplier(id("minecraft:block.stone.step")));
        assertEquals(1, s.multiplier(id("bloodstone:metro.ambience.00")));
    }
    @Test void legacyWeaponSettingsCannotMuteVanillaExplosions() {
        var p = settings(); p.abilities.put("sculk.explosion", 0d); p.abilities.put("orbital.explosion", .8);
        assertEquals(1, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:entity.generic.explode")));
        p.abilities.put("sculk.explosion", .8); p.abilities.put("orbital.explosion", 0d);
        assertEquals(1, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:entity.generic.explode")));
        p.abilities.put("cloud.activation", 0d); p.abilities.put("mirror.activation", .8);
        assertEquals(0, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:block.beacon.activate")));
    }
    @Test void resolvedFileAliasesWorkWithoutDoubleAttenuationOrNamespaceWideMuting() {
        var p = settings(); p.minecraftVolume = .4; p.volume = .5;
        p.abilities.put("gamble.jackpot_start", .2); p.killEffectsVolume = .25;
        var s = LegendarySoundVolume.prepare(p);
        assertEquals(.04f, s.multiplier(id("bloodstone:gamble_sword.gamble_sword2"), id("bloodstone:gamble_sword/gamble_sword2")), .000001f);
        assertEquals(.04f, s.multiplier(id("minecraft:server_alias"), id("bloodstone:gamble_sword/gamble_sword2")), .000001f);
        assertEquals(.1f, s.multiplier(id("minecraft:server_alias"), id("blooddonate:custom/big_ufo")), .000001f);
        assertEquals(.4f, s.multiplier(id("minecraft:server_alias"), id("bloodstone:metro/ambience/00")), .000001f);
        assertEquals(.4f, s.multiplier(id("minecraft:server_alias"), id("other:custom/big_ufo")), .000001f);
        assertThrows(UnsupportedOperationException.class, () -> s.soundFiles().clear());
        p.enabled = false;
        assertEquals(1, LegendarySoundVolume.prepare(p).multiplier(id("minecraft:server_alias"), id("blooddonate:custom/big_ufo")));
    }
    @Test void vanillaExplosionsAndMinecartsIgnoreAbilityAndFileGains() {
        var p = settings(); p.volume = 0; p.killEffectsVolume = 0;
        var prepared = LegendarySoundVolume.prepare(p);
        for (String event : new String[]{"entity.generic.explode", "entity.tnt.primed", "entity.minecart.riding", "entity.minecart.inside", "entity.creeper.primed"}) {
            var key = id("minecraft:" + event);
            assertEquals(1, prepared.multiplier(key));
            var explicit = new LegendarySoundVolume.Snapshot(.6f, java.util.Map.of(key, 0f), java.util.Map.of(id("bloodstone:test/explosion"), 0f));
            assertEquals(.6f, explicit.multiplier(key, id("bloodstone:test/explosion")));
        }
    }
}
