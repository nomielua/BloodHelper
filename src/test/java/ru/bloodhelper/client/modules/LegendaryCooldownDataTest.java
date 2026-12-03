package ru.bloodhelper.client.modules;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegendaryCooldownDataTest {
    private static final String BOOST = "bloodstone:uwlegendary_lyogkayabulava_primarycooldown";
    private static final String SECOND = "bloodstone:uwlegendary_lyogkayabulava_secondarycooldown";

    @Test void decodesRealLightMaceProtocolWithRecognizableBoostAndAnIndependentUnknownAbility() {
        var pdc = marker();
        pdc.put("ulegendary:weapon_type", "lyogkayabulava");
        pdc.put(BOOST, 35835002130L);
        // Synthetic second ability proves there is no one-timer-per-weapon merge; its action is not invented.
        pdc.put(SECOND, 35835002500L);
        var weapon = LegendaryCooldownData.parse(pdc, "bloodstone:tools/lite_mace/default/lite_mace", "minecraft:mace").orElseThrow();
        assertEquals("bloodstone:lyogkayabulava", weapon.weaponKey());
        assertEquals(2, weapon.timers().size());
        assertEquals("BOOST", weapon.timers().get(0).icon());
        assertEquals("ABILITY", weapon.timers().get(1).icon());
        assertEquals(35835002130L, weapon.timers().get(0).deadlineEpochTicks());
        assertThrows(UnsupportedOperationException.class, () -> weapon.timers().clear());
    }

    @Test void rejectsUnmarkedItemsAndDoesNotTurnNamesModelsOrVanillaDurationIntoTimers() {
        assertTrue(LegendaryCooldownData.parse(Map.of(BOOST, 35835002130L),
                "bloodstone:tools/lite_mace/default/lite_mace", "minecraft:mace").isEmpty());
        assertTrue(LegendaryCooldownData.parse(Map.of("bloodstone:islegendaryweapon", "true", BOOST, 35835002130L), null, null).isEmpty());
        var pdc = marker();
        pdc.put("minecraft:use_cooldown", 30L);
        pdc.put("otherplugin:cooldown", 35835002130L);
        assertTrue(LegendaryCooldownData.parse(pdc, null, null).isEmpty());
    }

    @Test void acceptsOnlyProviderLongTagsAndWellFormedBloodstoneCooldownKeys() {
        var pdc = marker();
        pdc.put(BOOST, "35835002130");
        pdc.put(SECOND, 35835002130d);
        pdc.put("bloodstone:shieldcooldown", 1200);
        pdc.put("bloodstone:teleportcooldown", -1L);
        pdc.put("bloodstone:broken cooldown", 35835002130L);
        pdc.put("bloodstone:cooldown", 35835002130L);
        assertTrue(LegendaryCooldownData.parse(pdc, null, null).isEmpty());
    }

    @Test void mapsOnlyAuditedActionNamesAndKeepsEveryGenericFrameworkCooldown() {
        var icons = Map.of("teleport", "TELEPORT", "shadow", "SHADOW", "shield", "SHIELD",
                "hornandmore_shrink_ray_ability", "SHRINK", "reaperscythemelee", "REAP",
                "hornandmore_poseidon_ability", "WAVE", "future_weapon_secondary", "ABILITY");
        for (var expected : icons.entrySet()) {
            var pdc = marker();
            pdc.put("bloodstone:" + expected.getKey() + "cooldown", 35835002130L);
            var parsed = LegendaryCooldownData.parse(pdc, null, null).orElseThrow();
            assertEquals(expected.getValue(), parsed.timers().getFirst().icon());
        }
    }

    @Test void opaqueInstanceUuidDistinguishesTwoCopiesAndDoesNotAffectAbilityKeys() {
        var first = marker();
        first.put("bloodstone:uuid", new byte[] {(byte) 0xAC, (byte) 0xED, 0, 5, 1});
        first.put(BOOST, 35835002130L);
        var second = new HashMap<>(first);
        second.put("bloodstone:uuid", new byte[] {(byte) 0xAC, (byte) 0xED, 0, 5, 2});
        var a = LegendaryCooldownData.parse(first, null, "minecraft:mace").orElseThrow();
        var b = LegendaryCooldownData.parse(second, null, "minecraft:mace").orElseThrow();
        assertNotEquals(a.itemKey(), b.itemKey());
        assertEquals(a.timers(), b.timers());
        assertEquals(a.weaponKey(), b.weaponKey());
    }

    @Test void oversizedMetadataIsRejectedAndModelFallbackRemainsBounded() {
        var pdc = marker();
        pdc.put("bloodstone:future_primarycooldown", 35835002130L);
        var parsed = LegendaryCooldownData.parse(pdc, "bloodstone:tools/future/default/future", null).orElseThrow();
        assertEquals("bloodstone:future", parsed.weaponKey());
        for (int i = 0; i < LegendaryCooldownData.MAX_METADATA_KEYS; i++) pdc.put("extra" + i, 1L);
        assertTrue(LegendaryCooldownData.parse(pdc, null, null).isEmpty());
    }

    private static Map<String, Object> marker() {
        var data = new HashMap<String, Object>();
        data.put("bloodstone:islegendaryweapon", (byte) 1);
        return data;
    }
}
