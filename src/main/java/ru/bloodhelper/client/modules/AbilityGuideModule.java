package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.AbilityGuideSettings;
import ru.bloodhelper.client.gui.UiLanguage;

/** Displays actual item lore. No inferred key combinations, damage or hidden cooldowns. */
public final class AbilityGuideModule {
    private static KeyMapping key;
    private AbilityGuideModule() {}
    public static void register(KeyMapping.Category category) {
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.ability_guide",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
    }
    public static void tick(Minecraft client) {
        boolean pressed = false;
        if (key != null) while (key.consumeClick()) pressed = true;
        if (pressed && client.gui.screen() == null && client.player != null && BloodHelperClient.config().abilityGuide.enabled)
            openScreen(null);
    }
    public static void openScreen(Screen parent) {
        Minecraft.getInstance().gui.setScreen(new AbilityGuideScreen(parent, captureHeld()));
    }
    public static String keyName() { return key == null ? "None" : key.getTranslatedKeyMessage().getString(); }
    public static AbilityGuideSettings.Entry captureHeld() {
        var client = Minecraft.getInstance();
        if (!BloodHelperClient.config().abilityGuide.enabled || client.player == null) return null;
        ItemStack item = client.player.getMainHandItem();
        if (!eligible(item)) item = client.player.getOffhandItem();
        if (!eligible(item)) return null;
        var entry = new AbilityGuideSettings.Entry();
        entry.name = AbilityGuideSettings.clean(UiLanguage.text(item.getHoverName()), 128);
        entry.itemId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        var model = item.get(DataComponents.ITEM_MODEL);
        var custom = item.get(DataComponents.CUSTOM_DATA);
        String type = custom == null ? "" : custom.copyTag().getCompoundOrEmpty("PublicBukkitValues")
                .getStringOr("ulegendary:weapon_type", "");
        String source = client.getCurrentServer() == null ? "local"
                : client.getCurrentServer().ip.strip().toLowerCase(Locale.ROOT);
        entry.id = identity(source, entry.itemId, type.isEmpty() ? String.valueOf(model) : type,
                item.getHoverName().getString());
        var lore = item.get(DataComponents.LORE);
        if (lore != null) for (var line : lore.lines().stream().limit(64).toList())
            entry.description.add(AbilityGuideSettings.clean(UiLanguage.text(line), 512));
        // Saving happens only after explicit open/refresh, never every tick or frame.
        var saved = BloodHelperClient.config().abilityGuide.remember(entry);
        BloodHelperClient.saveConfig();
        return saved;
    }
    private static boolean eligible(ItemStack item) {
        if (item.isEmpty()) return false;
        var lore = item.get(DataComponents.LORE);
        var model = item.get(DataComponents.ITEM_MODEL);
        return (lore != null && !lore.lines().isEmpty())
                || (model != null && model.getNamespace().equals("bloodstone"));
    }
    static String identity(String server, String itemId, String model, String name) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    (server + '\u0000' + itemId + '\u0000' + model + '\u0000' + name).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
