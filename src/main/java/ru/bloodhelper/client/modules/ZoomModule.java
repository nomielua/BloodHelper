package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ZoomSettings;

/** Opt-in hold-MMB zoom; Minecraft Controls remains the source of the binding. */
public final class ZoomModule {
    private static final ZoomState STATE = new ZoomState();
    private static KeyMapping binding;
    private static int pendingPresses;
    private static InputConstants.Key observedKey;
    private static ZoomSettings observedSettings;
    private static boolean physicalHeld, capturedMouse, capturedKey;

    private ZoomModule() {}

    public static void register(KeyMapping.Category category) {
        binding = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.zoom",
                InputConstants.Type.MOUSE, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE, category));
    }

    public static void tick(Minecraft client) { update(client); }

    private static void update(Minecraft client) {
        syncBinding();
        var config = BloodHelperClient.config();
        if (observedSettings != config.zoom) {
            observedSettings = config.zoom;
            STATE.reset();
        }
        STATE.configure(config.zoom);
        if (binding != null) while (binding.consumeClick()) { /* Input edges are observed directly. */ }
        int presses = pendingPresses;
        pendingPresses = 0;
        boolean available = available(client);
        boolean guiRelease = config.zoom.enabled && binding != null && client.level != null
                && client.player != null && !client.player.isDeadOrDying()
                && client.gui.screen() != null && client.isWindowActive();
        if (guiRelease) STATE.suspend(physicalHeld, config.zoom.toggle);
        else STATE.input(available, physicalHeld, presses, config.zoom.toggle);
        // Continue the camera transition while the inventory owns the mouse.
        if (available || guiRelease) STATE.advance(System.nanoTime());
    }

    private static boolean available(Minecraft client) {
        return BloodHelperClient.config().zoom.enabled && binding != null && client.level != null
                && client.player != null && !client.player.isDeadOrDying()
                && client.gui.screen() == null && client.gui.overlay() == null && client.isWindowActive()
                && client.mouseHandler.isMouseGrabbed();
    }

    /** Pure conflict arbitration: independent of which input mixin executes first. */
    public static boolean claimsBinding(Minecraft client, KeyMapping candidate) {
        return available(client) && candidate != null
                && KeyMappingHelper.getBoundKeyOf(binding).equals(KeyMappingHelper.getBoundKeyOf(candidate));
    }

    public static boolean keyAction(Minecraft client, long window, int action, KeyEvent event) {
        if (binding == null || window != client.getWindow().handle()) return false;
        syncBinding();
        if (!binding.matches(event)) return false;
        if (action == com.mojang.blaze3d.platform.InputConstants.RELEASE) {
            physicalHeld = false;
            boolean captured = capturedKey;
            capturedKey = false;
            update(client);
            return captured;
        }
        if (action == com.mojang.blaze3d.platform.InputConstants.REPEAT) return capturedKey && available(client);
        if (action != com.mojang.blaze3d.platform.InputConstants.PRESS) return false;
        physicalHeld = true;
        capturedKey = available(client);
        if (capturedKey) pendingPresses++;
        update(client);
        return capturedKey;
    }

    public static boolean mouseAction(Minecraft client, long window, MouseButtonInfo info, int action) {
        if (binding == null || window != client.getWindow().handle()) return false;
        syncBinding();
        if (!binding.matchesMouse(new MouseButtonEvent(0, 0, info))) return false;
        if (action == com.mojang.blaze3d.platform.InputConstants.RELEASE) {
            physicalHeld = false;
            boolean captured = capturedMouse;
            capturedMouse = false;
            update(client);
            return captured;
        }
        if (action != com.mojang.blaze3d.platform.InputConstants.PRESS) return false;
        physicalHeld = true;
        capturedMouse = available(client);
        if (capturedMouse) pendingPresses++;
        update(client);
        return capturedMouse;
    }

    public static boolean scroll(Minecraft client, long window, double vertical) {
        if (window != client.getWindow().handle() || !available(client) || !Double.isFinite(vertical) || vertical == 0)
            return false;
        update(client);
        double delta = (client.options.discreteMouseScroll().get() ? Math.signum(vertical) : vertical)
                * client.options.mouseWheelSensitivity().get();
        boolean consumed = STATE.scroll(delta);
        if (consumed) STATE.advance(System.nanoTime());
        return consumed;
    }

    private static void syncBinding() {
        InputConstants.Key current = binding == null ? null : KeyMappingHelper.getBoundKeyOf(binding);
        if (current != observedKey) {
            observedKey = current;
            physicalHeld = capturedMouse = capturedKey = false;
            pendingPresses = 0;
            STATE.reset();
        }
    }

    public static float scaleFov(float originalFov) {
        if (!BloodHelperClient.config().zoom.enabled) {
            resetDisabledState();
            return originalFov;
        }
        update(Minecraft.getInstance());
        return STATE.fov(originalFov);
    }

    /** Zoomify's relative view bobbing: divide by lerp(0.2, 1, zoom divisor). */
    public static double bobbingScale() {
        var settings = BloodHelperClient.config().zoom;
        if (!settings.enabled || !settings.relativeViewBobbing) return 1;
        update(Minecraft.getInstance());
        return 1 / (1 + .2 * (STATE.divisor() - 1));
    }

    public static double sensitivityScale() {
        if (!BloodHelperClient.config().zoom.enabled) {
            resetDisabledState();
            return 1.0;
        }
        update(Minecraft.getInstance());
        return STATE.sensitivity();
    }

    private static void resetDisabledState() {
        if (STATE.zooming() || STATE.amount() != 0 || pendingPresses != 0) {
            STATE.input(false, physicalHeld, 0, BloodHelperClient.config().zoom.toggle);
            pendingPresses = 0;
        }
    }

    public static void reset() {
        STATE.reset();
        physicalHeld = capturedMouse = capturedKey = false;
        pendingPresses = 0;
    }

    public static String keyName() {
        return binding == null ? "MMB" : binding.getTranslatedKeyMessage().getString();
    }
}
