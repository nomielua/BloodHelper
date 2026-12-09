package ru.bloodhelper.client.compat;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.gui.BloodHelperScreen;

/** Compatibility entry points belonging only to the separately packaged Lunar edition. */
public final class ClientDistribution {
    private static boolean pendingMenu;
    private ClientDistribution() {}

    public static boolean lunarClient() { return BuildDistribution.LUNAR_CLIENT; }
    public static int defaultMenuKey() { return lunarClient() ? GLFW.GLFW_KEY_INSERT : GLFW.GLFW_KEY_RIGHT_SHIFT; }
    public static String defaultMenuKeyName() { return lunarClient() ? "Insert" : "Right Shift"; }
    // A separate options.txt key prevents an old Right Shift binding from shadowing Lunar's menu.
    public static String menuBindingId() { return lunarClient() ? "key.bloodhelper.menu_lunar" : "key.bloodhelper.menu"; }
    public static String displaySuffix() { return lunarClient() ? " · Lunar" : ""; }

    public static void initialize() {
        if (!lunarClient()) return;
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommandManager.literal("bloodhelper").executes(context -> {
                    pendingMenu = true;
                    return 1;
                })));
        // Opening inside command execution would be undone by ChatScreen closing itself.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!pendingMenu) return;
            pendingMenu = false;
            if (client.player != null && client.level != null && client.getOverlay() == null
                    && (client.screen == null || client.screen instanceof ChatScreen))
                client.setScreen(new BloodHelperScreen(null));
        });
        LoggerFactory.getLogger("BloodHelper/Lunar").info(
                "Lunar distribution: independent Insert menu binding and local /bloodhelper command enabled");
    }
}
