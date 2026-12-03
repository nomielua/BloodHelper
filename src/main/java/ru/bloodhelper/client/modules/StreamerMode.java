package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.StreamerSettings;

/** Render-time guards also cover messages and screens that existed before the toggle. */
public final class StreamerMode {
    private static KeyMapping toggle;
    private StreamerMode() {}

    public static void register(KeyMapping.Category category) {
        toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.streamer_toggle",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
    }

    public static void tick(Minecraft client) {
        boolean pressed = false;
        if (toggle != null) while (toggle.consumeClick()) pressed = true;
        if (!pressed || client.player == null || client.gui.screen() != null) return;
        settings().enabled = !settings().enabled;
        BloodHelperClient.saveConfig();
    }

    public static String keyName() { return toggle == null ? "None" : toggle.getTranslatedKeyMessage().getString(); }

    private static StreamerSettings settings() { return BloodHelperClient.config().streamer; }
    public static boolean enabled() { return settings().enabled; }
    // Remote feature controls must never reveal privacy fields the player chose to hide.
    private static StreamerSettings privacySettings() { return ru.bloodhelper.client.config.ConfigStore.get().streamer; }
    public static boolean hideChat() { return privacySettings().hidesChat(); }
    public static boolean hideCoordinates() { return privacySettings().hidesCoordinates(); }
    public static boolean hideServerAddress() { return privacySettings().hidesServerAddress(); }
    public static boolean hideNickname() { return privacySettings().hidesNickname(); }
    public static boolean hideServerOverlays() { return privacySettings().hidesServerOverlays(); }
    public static boolean hideNametags() { return privacySettings().hidesNametags(); }
    public static boolean hideDebug() { return privacySettings().hidesDebug(); }
    public static String displayName(String original) { return privacySettings().displayName(original); }
}
