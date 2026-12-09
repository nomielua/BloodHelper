package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import ru.bloodhelper.client.BloodHelperClient;

/** Mouse deltas affect only the camera; the player keeps their original aim and movement direction. */
public final class FreeLookModule {
    private static KeyMapping binding;
    private static CameraType previous;
    private static boolean active, ignoreHeldKey;
    private static float yaw, pitch;
    private FreeLookModule() {}
    public static void register(KeyMapping.Category category) {
        binding = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.bloodhelper.freeLook", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
    }
    public static void tick(Minecraft mc) {
        var s = BloodHelperClient.config().freeLook;
        boolean press = false; if (binding != null) while (binding.consumeClick()) press = !press;
        if (!ru.bloodhelper.client.compat.OptionalMixinHooks.freeLook() || !s.enabled || mc.player == null || mc.getCameraEntity() != mc.player || mc.level == null || mc.screen != null || mc.getOverlay() != null
                || !mc.isWindowActive() || !mc.mouseHandler.isMouseGrabbed() || mc.player.isDeadOrDying() || mc.player.isSleeping()) { reset(); return; }
        // F5 is an explicit user camera change; never overwrite it when releasing FreeLook.
        if (active && mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) { active = false; previous = null; ignoreHeldKey = !s.toggle; return; }
        if (ignoreHeldKey) { if (!s.toggle && binding != null && binding.isDown()) return; ignoreHeldKey = false; }
        boolean requested = s.toggle ? press ? !active : active : binding != null && binding.isDown();
        if (requested && !active) {
            previous = mc.options.getCameraType(); yaw = mc.player.getYRot(); pitch = mc.player.getXRot();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); active = true;
        } else if (!requested) reset();
    }
    public static boolean turn(double dx, double dy) {
        tick(Minecraft.getInstance()); if (!active) return false;
        double sensitivity = BloodHelperClient.config().freeLook.sensitivity;
        yaw = (float)((yaw + dx * .15 * sensitivity) % 360);
        pitch = (float)Math.clamp(pitch + dy * .15 * sensitivity, -90, 90); return true;
    }
    public static boolean active() { return active && BloodHelperClient.config().freeLook.enabled && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK; }
    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }
    public static String keyName() { return binding == null ? "V" : binding.getTranslatedKeyMessage().getString(); }
    public static void reset() {
        if (active && previous != null && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK)
            Minecraft.getInstance().options.setCameraType(previous);
        active = false; previous = null; ignoreHeldKey = false;
    }
}
