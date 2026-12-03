package ru.bloodhelper.client.modules;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;

/** Identifies server-provided items; literal/anvil names are deliberately not identifiers. */
public final class LegendarySizeModule {
    private LegendarySizeModule() { }
    public static String identifyForHand(ItemStack stack) {
        if (!BloodHelperClient.config().legendarySize.enabled || !canScale(stack)) return null;
        return selectedIdentity(stack);
    }
    public static boolean canScale(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom != null) {
            var values = custom.copyTag().getCompoundOrEmpty("PublicBukkitValues");
            if (values.getByteOr("bloodstone:islegendaryweapon", (byte)0) == 1
                    || !values.getStringOr("ulegendary:weapon_type", "").isBlank()) return false;
        }
        return identify(stack) == null;
    }
    private static String selectedIdentity(ItemStack stack) {
        var settings = BloodHelperClient.config().legendarySize;
        if (settings.enabled && stack != null && !stack.isEmpty() && !settings.selectedItems.isEmpty()) {
            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (settings.selectedItems.stream().anyMatch(e -> e.item.itemId.equals(itemId) && e.handEnabled)) {
                String key = DropGuardModule.capture(stack).key();
                var selected = settings.selected(key);
                if (selected != null && selected.handEnabled) return "selected:" + key;
            }
        }
        return null;
    }
    public static boolean addSelected(ItemStack stack) {
        if (!canScale(stack)) return false;
        var settings = BloodHelperClient.config().legendarySize;
        var entry = DropGuardModule.capture(stack);
        if (settings.selectedItems.size() >= ru.bloodhelper.client.config.DropGuardSettings.MAX_ITEMS
                || settings.selected(entry.key()) != null) return false;
        settings.selectedItems.add(new ru.bloodhelper.client.config.LegendarySizeSettings.SelectedItem(entry));
        BloodHelperClient.saveConfig(); return true;
    }
    public static String identify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var model = stack.get(DataComponents.ITEM_MODEL);
        String id = LegendaryItemCatalog.model(model == null ? null : model.toString());
        if (id != null) return id;
        id = translation(stack.getHoverName(), 0, new int[]{0});
        if (id != null) return id;
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return null;
        var pdc = custom.copyTag().getCompoundOrEmpty("PublicBukkitValues");
        if (pdc.size() > 128 || pdc.getByteOr("bloodstone:islegendaryweapon", (byte)0) != 1) return null;
        id = LegendaryItemCatalog.type(pdc.getStringOr("ulegendary:weapon_type", ""));
        if (id != null) return id;
        var data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        Float number = data == null ? null : data.getFloat(0);
        if (number == null || !Float.isFinite(number) || number != Math.floor(number)) return null;
        return legacyModel(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), number.intValue());
    }
    private static String translation(Component value, int depth, int[] count) {
        if (value == null || depth > 8 || count[0]++ >= 32) return null;
        if (value.getContents() instanceof TranslatableContents content) {
            String id = LegendaryItemCatalog.translation(content.getKey());
            if (id != null) return id;
        }
        for (var sibling : value.getSiblings()) {
            String id = translation(sibling, depth + 1, count);
            if (id != null) return id;
        }
        return null;
    }
    // Exact CustomModelData values from the local Bloodstone pack, with a required server PDC marker.
    static String legacyModel(String item, int model) {
        return switch (item + '/' + model) {
            case "minecraft:bow/995" -> "poseidon_trident";
            case "minecraft:bow/997" -> "shrink_ray";
            case "minecraft:bow/4023" -> "artemis_bow";
            case "minecraft:diamond_sword/99" -> "midas_sword";
            case "minecraft:diamond_sword/1001" -> "shadow_blade";
            case "minecraft:diamond_sword/1444" -> "emerald_blade";
            case "minecraft:diamond_sword/2017" -> "excalibur";
            case "minecraft:diamond_sword/2024" -> "dragon_katana";
            case "minecraft:diamond_sword/5556" -> "frost_sword";
            case "minecraft:goat_horn/996" -> "ravager_horn";
            case "minecraft:iron_hoe/1450" -> "reaper_scythe";
            case "minecraft:iron_sword/998" -> "villager_staff";
            case "minecraft:netherite_sword/7492" -> "cloud_sword";
            case "minecraft:stone_axe/1330" -> "mjolnir";
            case "minecraft:stone_sword/994" -> "hypnosis_staff";
            default -> null;
        };
    }
    public static float scale(String id, ItemDisplayContext context) {
        return id == null ? 1 : BloodHelperClient.config().legendarySize.scale(id, context != null && context.firstPerson());
    }
}
