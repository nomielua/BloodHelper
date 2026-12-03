package ru.bloodhelper.client.compat;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.gui.BloodHelperScreen;

/** Compatibility entry points belonging only to the separately packaged Lunar edition. */
public final class ClientDistribution {
    private static boolean pendingMenu;
    private ClientDistribution() {}

    public static boolean lunarClient() { return BuildDistribution.LUNAR_CLIENT; }
    public static int defaultMenuKey() { return lunarClient() ? InputConstants.KEY_INSERT : InputConstants.KEY_RSHIFT; }
    public static String defaultMenuKeyName() { return lunarClient() ? "Insert" : "Right Shift"; }
    // A separate options.txt key prevents an old Right Shift binding from shadowing Lunar's menu.
    public static String menuBindingId() { return lunarClient() ? "key.bloodhelper.menu_lunar" : "key.bloodhelper.menu"; }
    public static String displaySuffix() { return lunarClient() ? " · Lunar" : ""; }

    public static void initialize() {
        if (!lunarClient()) return;
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                ClientCommands.literal("bloodhelper").executes(context -> {
                    pendingMenu = true;
                    return 1;
                })));
        // Opening inside command execution would be undone by ChatScreen closing itself.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!pendingMenu) return;
            pendingMenu = false;
            if (client.player != null && client.level != null && client.gui.overlay() == null
                    && (client.gui.screen() == null || client.gui.screen() instanceof ChatScreen))
                client.gui.setScreen(new BloodHelperScreen(null));
        });
        LoggerFactory.getLogger("BloodHelper/Lunar").info(
                "Lunar distribution: independent Insert menu binding and local /bloodhelper command enabled");
    }
}
