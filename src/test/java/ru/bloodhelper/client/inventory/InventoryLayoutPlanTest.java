package ru.bloodhelper.client.inventory;

import java.util.Arrays;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventoryLayoutPlanTest {
    @BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        // Since 26.1, item defaults are bound after the dynamic registries load.
        net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                .build(net.minecraft.data.registries.VanillaRegistries.createWorldLookup())
                .forEach(net.minecraft.core.component.DataComponentInitializers.PendingComponents::apply);
    }
    private static ItemStack[] empty() {
        ItemStack[] a = new ItemStack[41]; Arrays.fill(a, ItemStack.EMPTY); return a;
    }
    private static boolean accepts(int slot, ItemStack item) {
        if (item.isEmpty() || slot < 36 || slot == 40) return true;
        var equip = item.get(DataComponents.EQUIPPABLE);
        return item.getCount() == 1 && equip != null && switch (slot) {
            case 36 -> equip.slot() == net.minecraft.world.entity.EquipmentSlot.FEET;
            case 37 -> equip.slot() == net.minecraft.world.entity.EquipmentSlot.LEGS;
            case 38 -> equip.slot() == net.minecraft.world.entity.EquipmentSlot.CHEST;
            case 39 -> equip.slot() == net.minecraft.world.entity.EquipmentSlot.HEAD;
            default -> false;
        };
    }
    private static ItemStack[] apply(ItemStack[] current, InventoryLayoutPlan.Plan p, boolean[] locked) {
        assertFalse(p.needsBuffer()); ItemStack[] a = current.clone();
        int before = Arrays.stream(a).mapToInt(ItemStack::getCount).sum();
        for (var swap : p.swaps()) {
            assertFalse(locked[swap.slot()]); assertFalse(locked[swap.hotbar()]);
            assertTrue(swap.hotbar() >= 0 && swap.hotbar() < 9);
            assertTrue(accepts(swap.slot(), a[swap.hotbar()]), "illegal equipment intermediate");
            assertTrue(accepts(swap.hotbar(), a[swap.slot()]));
            var t = a[swap.slot()]; a[swap.slot()] = a[swap.hotbar()]; a[swap.hotbar()] = t;
        }
        assertEquals(before, Arrays.stream(a).mapToInt(ItemStack::getCount).sum()); return a;
    }
    @Test void equipsAllArmorAndShieldWithoutPuttingBufferItemsInArmorSlots() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        var gear = new net.minecraft.world.item.Item[]{Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_HELMET, Items.SHIELD};
        for (int i = 0; i < gear.length; i++) { a[9+i] = new ItemStack(gear[i]); wanted[36+i] = a[9+i].copy(); }
        a[8] = new ItemStack(Items.STONE, 64); wanted[8] = a[8].copy();
        a[39] = new ItemStack(Items.IRON_HELMET); wanted[9] = a[39].copy();
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        var result = apply(a, p, locks); assertEquals(0, p.missing());
        for (int i = 0; i < 41; i++) assertTrue(ItemStack.matches(wanted[i], result[i]), "slot " + i);
    }
    @Test void legacyProfileNeverUnequipsArmorOrOffhand() {
        var a = empty(); var wanted = new ItemStack[36]; Arrays.fill(wanted, ItemStack.EMPTY);
        a[39] = new ItemStack(Items.DIAMOND_HELMET); a[40] = new ItemStack(Items.SHIELD);
        a[11] = new ItemStack(Items.APPLE, 5); wanted[0] = a[11].copy();
        var locks = new boolean[41]; var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        var result = apply(a, p, locks);
        assertSame(a[39], result[39]); assertSame(a[40], result[40]); assertTrue(result[0].is(Items.APPLE));
    }
    @Test void lockedEquipmentAndLockedSourceAreNeverMoved() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        a[39] = new ItemStack(Items.IRON_HELMET); wanted[39] = new ItemStack(Items.DIAMOND_HELMET);
        a[12] = new ItemStack(Items.SHIELD); wanted[40] = a[12].copy(); locks[39] = true; locks[12] = true;
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        var result = apply(a, p, locks); assertSame(a[39], result[39]); assertSame(a[12], result[12]); assertTrue(result[40].isEmpty());
    }
    @Test void missingEquipmentDoesNotTakeOffTheCurrentlyWornItem() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        a[39] = new ItemStack(Items.IRON_HELMET); wanted[39] = new ItemStack(Items.DIAMOND_HELMET);
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        assertEquals(1, p.missing()); assertSame(a[39], apply(a, p, locks)[39]);
    }
    @Test void emptyEquipmentSlotsUnequipOnlyIntoAvailableInventorySpace() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41]; a[40] = new ItemStack(Items.SHIELD);
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        var result = apply(a, p, locks); assertTrue(result[40].isEmpty());
        assertEquals(1, Arrays.stream(result).filter(s -> s.is(Items.SHIELD)).count());
        for (int i = 0; i < 36; i++) a[i] = new ItemStack(Items.STONE, 64);
        p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        assertSame(a[40], apply(a, p, locks)[40]); assertEquals(1, p.missing());
    }
    @Test void armorCanComeFromOffhandAndDamageDoesNotBreakMatching() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        a[40] = new ItemStack(Items.DIAMOND_HELMET); a[40].setDamageValue(12);
        wanted[39] = new ItemStack(Items.DIAMOND_HELMET);
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        assertEquals(0, p.missing()); var result = apply(a, p, locks); assertEquals(12, result[39].getDamageValue());
    }
    @Test void allHotbarSlotsLockedReturnsNoPartialEquipmentPlan() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        Arrays.fill(locks, 0, 9, true); a[12] = new ItemStack(Items.DIAMOND_BOOTS); wanted[36] = a[12].copy();
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        assertTrue(p.needsBuffer()); assertTrue(p.swaps().isEmpty());
    }
    @Test void rejectsIncompatibleArmorWithoutSendingAForbiddenSwap() {
        var a = empty(); var wanted = empty(); var locks = new boolean[41];
        a[10] = new ItemStack(Items.STONE, 64); wanted[39] = a[10].copy();
        var p = InventoryLayoutPlan.create(a, wanted, locks, InventoryLayoutPlanTest::accepts);
        assertTrue(apply(a, p, locks)[39].isEmpty()); assertEquals(1, p.missing());
    }
}
