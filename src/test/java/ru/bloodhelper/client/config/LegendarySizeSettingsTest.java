package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.modules.LegendaryItemCatalog;
import ru.bloodhelper.client.modules.LegendarySizeModule;
import static org.junit.jupiter.api.Assertions.*;

class LegendarySizeSettingsTest {
    @Test void exactFamiliesIncludeShieldButNotVanillaOrHats() {
        assertEquals("netherite_shield", LegendaryItemCatalog.model("bloodstone:tools/netherite_shield/default/netherite_shield"));
        assertEquals("glove", LegendaryItemCatalog.model("bloodstone:tools/glove/default/left/stage_3/glove"));
        assertNull(LegendaryItemCatalog.model("minecraft:shield"));
        assertNull(LegendaryItemCatalog.model("other:tools/netherite_shield/default/shield"));
        assertNull(LegendaryItemCatalog.model("bloodstone:ui/netherite_shield"));
        assertNull(LegendaryItemCatalog.model("blooddonate:item/hats/legendary_wreath/midas_sword"));
        assertEquals("rail_gun", LegendaryItemCatalog.translation("bloodstone.uwlegendary.item.relsatron.name"));
        assertEquals("bloodsword", LegendaryItemCatalog.translation("legendary.uwlegendary.bloodsword.mace.name"));
        assertNull(LegendaryItemCatalog.translation("item.minecraft.shield"));
        assertEquals(LegendaryItemCatalog.weapons().size(), LegendaryItemCatalog.weapons().stream().map(LegendaryItemCatalog.Weapon::id).distinct().count());
    }
    @Test void ordinaryItemsCanScaleButLegendaryModelsAndServerMarkersCannot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
        var plain = new ItemStack(Items.SHIELD);
        assertTrue(LegendarySizeModule.canScale(plain));

        var legendaryModel = plain.copy();
        legendaryModel.set(DataComponents.ITEM_MODEL,
                Identifier.parse("bloodstone:tools/netherite_shield/default/netherite_shield"));
        assertFalse(LegendarySizeModule.canScale(legendaryModel));

        var tagged = plain.copy();
        var values = new CompoundTag();
        values.putByte("bloodstone:islegendaryweapon", (byte) 1);
        var custom = new CompoundTag();
        custom.put("PublicBukkitValues", values);
        tagged.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        assertFalse(LegendarySizeModule.canScale(tagged));
    }

    @Test void legacyWeaponScalesAreIgnoredAndDoNotPersist() {
        var gson = new Gson();
        var settings = gson.fromJson("""
                {"enabled":true,"handScales":{"netherite_shield":0.2,"midas_sword":0.3},
                 "selectedItems":[{"item":{"itemId":"minecraft:shield",
                      "itemModel":"bloodstone:tools/netherite_shield/default/netherite_shield"},"percent":500}]}
                """, LegendarySizeSettings.class);
        settings.sanitize();
        assertTrue(settings.enabled);
        assertTrue(settings.selectedItems.isEmpty());
        assertEquals(1f, settings.scale("netherite_shield", true));
        assertEquals(1f, settings.scale("midas_sword", false));
        assertFalse(gson.toJson(settings).contains("handScales"));
    }

    @Test void legacyDroppedSettingsAreIgnoredAndDoNotPersist() {
        var gson = new Gson();
        var c = gson.fromJson("""
                {"enabled":true,"enlargeDropped":true,"scaleAllDropped":true,"droppedScale":3.0,
                 "selectedItems":[{"item":{"itemId":"minecraft:diamond"},"percent":65,
                                   "droppedEnabled":true,"droppedPercent":300}]}
                """, LegendarySizeSettings.class);
        c.sanitize();
        String id = "selected:" + c.selectedItems.getFirst().item.key();
        assertEquals(.65f, c.scale(id, true));
        assertEquals(1, c.scale(id, false));
        assertEquals(1, c.scale("netherite_shield", false));
        String saved = gson.toJson(c);
        assertFalse(saved.contains("Dropped"));
        assertFalse(saved.contains("dropped"));
    }
}
