package ru.bloodhelper.client.modules;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LegendarySoundVolumeTest {
    @Test void attenuationUsesVanillaBaseClampAndPreservesMinecraftSliders() {
        // A server sound can have base volume 4 to enlarge audible range. Its gain still clamps
        // to 1 before Minecraft's category/master factors; a 25% knob must really yield 25%.
        float vanillaGain = Math.clamp(4f, 0, 1) * .6f * .8f;
        float multiplier = LegendarySoundGain.multiplier(true, .5, .5);
        assertEquals(.12f, LegendarySoundGain.apply(vanillaGain, multiplier), .000001f);
        assertEquals(0, LegendarySoundGain.apply(0, multiplier));
        var entry = LegendarySoundCatalog.entries().stream().findFirst().orElseThrow();
        var settings = new ClientConfig.LegendarySoundSettings();
        settings.enabled = true;
        settings.minecraftVolume = .4;
        settings.volume = .5;
        settings.abilities.put(entry.id(), .5);
        var snapshot = LegendarySoundVolume.prepare(settings);
        assertEquals(.048f, LegendarySoundGain.apply(vanillaGain,
                snapshot.multiplier(Identifier.parse(entry.events().getFirst()))), .000001f);
        assertEquals(.192f, LegendarySoundGain.apply(vanillaGain,
                snapshot.multiplier(Identifier.parse("minecraft:entity.zombie.ambient"))), .000001f);
        assertEquals(vanillaGain, LegendarySoundGain.apply(vanillaGain,
                LegendarySoundGain.multiplier(false, 0, 0)));
    }

    @Test void badSettingsCannotAmplifyAndOffAlwaysPreservesVanilla() {
        for (double overall : new double[]{-10, 0, .2, 1, 50, Double.NaN, Double.POSITIVE_INFINITY}) {
            for (double ability : new double[]{-4, 0, .4, 1, 3, Double.NaN, Double.NEGATIVE_INFINITY}) {
                float gain = LegendarySoundGain.multiplier(true, overall, ability);
                assertTrue(Float.isFinite(gain) && gain >= 0 && gain <= 1);
                assertTrue(LegendarySoundGain.apply(.75f, gain) <= .75f);
                assertEquals(1, LegendarySoundGain.multiplier(false, overall, ability));
            }
        }
        assertEquals(1, LegendarySoundGain.multiplier(true, Double.NaN, Double.POSITIVE_INFINITY));
        var settings = new ClientConfig.LegendarySoundSettings();
        settings.enabled = true;
        var ordinary = Identifier.parse("minecraft:music.game");
        for (double minecraftVolume : new double[]{-10, 0, .2, 1, 50, Double.NaN, Double.POSITIVE_INFINITY}) {
            settings.minecraftVolume = minecraftVolume;
            float gain = LegendarySoundVolume.prepare(settings).multiplier(ordinary);
            assertEquals((float) LegendarySoundGain.bounded(minecraftVolume), gain);
            assertTrue(Float.isFinite(gain) && gain >= 0 && gain <= 1);
        }
        settings.minecraftVolume = 0;
        settings.enabled = false;
        assertEquals(1, LegendarySoundVolume.prepare(settings).multiplier(ordinary));
    }

    @Test void onlyCataloguedEventIdsGetExtraAttenuationBeyondTheExplicitMinecraftScalar() {
        var entry = LegendarySoundCatalog.entries().stream().findFirst().orElseThrow();
        var settings = new ClientConfig.LegendarySoundSettings();
        settings.enabled = true;
        settings.volume = .5;
        settings.abilities.put(entry.id(), .4);
        settings.abilities.put("minecraft:entity.player.levelup", 0d);
        var snapshot = LegendarySoundVolume.prepare(settings);
        for (String event : entry.events()) {
            Identifier id = Identifier.parse(event);
            assertEquals(.2f, snapshot.multiplier(id), .000001f);
            assertEquals(1, snapshot.multiplier(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_unlisted")));
            assertEquals(1, snapshot.multiplier(Identifier.fromNamespaceAndPath(id.getNamespace(), "sounds/" + id.getPath() + ".ogg")));
        }
        assertEquals(1, snapshot.multiplier(Identifier.parse("minecraft:entity.player.levelup")));
        assertEquals(1, snapshot.multiplier(Identifier.parse("unrelated:legendary.weapon")));
        settings.minecraftVolume = .6;
        var globallyReduced = LegendarySoundVolume.prepare(settings);
        for (String event : entry.events()) {
            Identifier id = Identifier.parse(event);
            assertEquals(.12f, globallyReduced.multiplier(id), .000001f);
            assertEquals(.6f, globallyReduced.multiplier(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_unlisted")));
            assertEquals(.6f, globallyReduced.multiplier(Identifier.fromNamespaceAndPath(id.getNamespace(), "sounds/" + id.getPath() + ".ogg")));
        }
        assertEquals(.6f, globallyReduced.multiplier(Identifier.parse("minecraft:entity.player.levelup")));
        assertEquals(.6f, globallyReduced.multiplier(Identifier.parse("unrelated:legendary.weapon")));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.gains().put(Identifier.parse("unrelated:legendary.weapon"), 0f));
    }

    @Test void snapshotsStayImmutableWhileConfigIsDraggedAndDisableRestoresAllGains() {
        var entry = LegendarySoundCatalog.entries().stream().findFirst().orElseThrow();
        Identifier event = Identifier.parse(entry.events().getFirst());
        var settings = new ClientConfig.LegendarySoundSettings();
        settings.enabled = true;
        settings.abilities.put(entry.id(), .3);
        var original = LegendarySoundVolume.prepare(settings);
        settings.abilities.put(entry.id(), 0d);
        var muted = LegendarySoundVolume.prepare(settings);
        assertEquals(.3f, original.multiplier(event));
        assertEquals(0, muted.multiplier(event));
        settings.minecraftVolume = 0;
        var globallyMuted = LegendarySoundVolume.prepare(settings);
        assertEquals(0, globallyMuted.multiplier(Identifier.parse("minecraft:music.game")));
        assertEquals(0, globallyMuted.multiplier(event));
        assertEquals(.3f, original.multiplier(event));
        settings.enabled = false;
        var disabled = LegendarySoundVolume.prepare(settings);
        assertEquals(1, disabled.multiplier(event));
        assertTrue(disabled.gains().isEmpty());
        assertEquals(Map.of(), LegendarySoundVolume.prepare(null).gains());
    }

    @Test void unchangedEffectiveSettingsDoNotRequestAnActiveChannelRefresh() {
        var settings = new ClientConfig.LegendarySoundSettings();
        try {
            LegendarySoundVolume.settingsChanged(settings);
            var disabled = LegendarySoundVolume.snapshot();
            settings.abilities.put("unknown-entry", .3);
            LegendarySoundVolume.settingsChanged(settings);
            assertSame(disabled, LegendarySoundVolume.snapshot());
            settings.enabled = true;
            LegendarySoundVolume.settingsChanged(settings);
            assertSame(disabled, LegendarySoundVolume.snapshot());
            settings.minecraftVolume = .5;
            LegendarySoundVolume.settingsChanged(settings);
            var globallyReduced = LegendarySoundVolume.snapshot();
            assertNotSame(disabled, globallyReduced);
            assertTrue(LegendarySoundVolume.active());
            assertTrue(globallyReduced.gains().isEmpty());
            assertEquals(.5f, LegendarySoundVolume.scale(1, Identifier.parse("minecraft:music.game")));
            LegendarySoundVolume.settingsChanged(settings);
            assertSame(globallyReduced, LegendarySoundVolume.snapshot());
            settings.volume = .25;
            LegendarySoundVolume.settingsChanged(settings);
            var reduced = LegendarySoundVolume.snapshot();
            assertNotSame(disabled, reduced);
            assertTrue(LegendarySoundVolume.active());
            LegendarySoundVolume.settingsChanged(settings);
            assertSame(reduced, LegendarySoundVolume.snapshot());
            settings.minecraftVolume = 0;
            LegendarySoundVolume.settingsChanged(settings);
            var allMuted = LegendarySoundVolume.snapshot();
            assertNotSame(reduced, allMuted);
            assertTrue(LegendarySoundVolume.active());
            settings.volume = .9;
            LegendarySoundVolume.settingsChanged(settings);
            assertSame(allMuted, LegendarySoundVolume.snapshot());
            settings.enabled = false;
            LegendarySoundVolume.settingsChanged(settings);
            assertFalse(LegendarySoundVolume.active());
            assertTrue(LegendarySoundVolume.snapshot().gains().isEmpty());
        } finally {
            LegendarySoundVolume.settingsChanged(new ClientConfig.LegendarySoundSettings());
        }
    }
}
