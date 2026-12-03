package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import ru.bloodhelper.client.BloodHelperClient;

/** Opt-in wheel. The input mixins stop only its opening press before vanilla pick-block. */
public final class QuickCommandsModule {
    private static KeyMapping binding;
    private QuickCommandsModule() {}

    public static void register(KeyMapping.Category category) {
        binding = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.quick_commands",
                InputConstants.Type.MOUSE, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE, category));
    }

    public static void tick(Minecraft client) {
        // Consume queued events even when disabled, so no stale press can open a screen later.
        boolean pressed = false;
        if (binding != null) while (binding.consumeClick()) pressed = true;
        if (pressed && canOpen(client)) open(client);
    }

    private static boolean canOpen(Minecraft client) {
        return binding != null && BloodHelperClient.config().quickCommands.enabled && client.player != null
                && client.getConnection() != null && client.gui.screen() == null && client.gui.overlay() == null
                && !ZoomModule.claimsBinding(client, binding);
    }

    public static boolean mousePress(Minecraft client, long window, MouseButtonInfo info, int action) {
        if (action != com.mojang.blaze3d.platform.InputConstants.PRESS || window != client.getWindow().handle() || !canOpen(client)) return false;
        if (!binding.matchesMouse(new MouseButtonEvent(0, 0, info))) return false;
        open(client);
        return true;
    }

    public static boolean keyPress(Minecraft client, long window, int action, KeyEvent event) {
        if (action != com.mojang.blaze3d.platform.InputConstants.PRESS || window != client.getWindow().handle() || !canOpen(client)
                || !binding.matches(event)) return false;
        open(client);
        return true;
    }

    private static void open(Minecraft client) {
        // Snapshot the four actions at open time. Editing/config changes cannot retarget a visible sector.
        client.gui.setScreen(new QuickCommandsScreen(BloodHelperClient.config().quickCommands));
    }

    public static void openEditor(Screen parent) { Minecraft.getInstance().gui.setScreen(new QuickCommandsEditorScreen(parent)); }
    public static String bindingName() { return binding == null ? "MMB" : binding.getTranslatedKeyMessage().getString(); }
    public static String keyName() { return bindingName(); }
}
