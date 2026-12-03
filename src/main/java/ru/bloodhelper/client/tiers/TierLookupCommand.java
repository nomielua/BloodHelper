package ru.bloodhelper.client.tiers;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** A local command; no command text is sent to the Minecraft server. */
public final class TierLookupCommand {
    private static String pendingName;
    private TierLookupCommand() {}
    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("checktiers").executes(context -> {
                    context.getSource().sendFeedback(Component.literal(tr("Использование: /checktiers <ник>", "Usage: /checktiers <name>")));
                    return 1;
                }).then(argument("nickname", StringArgumentType.word()).suggests((context, builder) -> {
                    String prefix = builder.getRemainingLowerCase();
                    var connection = context.getSource().getClient().getConnection();
                    if (connection != null) connection.getOnlinePlayers().stream().limit(256)
                            .map(player -> player.getProfile().name()).filter(name -> name.toLowerCase(java.util.Locale.ROOT).startsWith(prefix))
                            .forEach(builder::suggest);
                    return builder.buildFuture();
                }).executes(context -> {
                    String name = StringArgumentType.getString(context, "nickname");
                    if (!name.matches("[A-Za-z0-9_]{1,16}")) {
                        context.getSource().sendError(Component.literal(tr("Ник: 1–16 латинских букв, цифр или _.", "Use 1–16 letters, numbers or _ for a player name.")));
                        return 0;
                    }
                    if (!BloodHelperClient.config().serverAllowsModule("otherTiers")) {
                        context.getSource().sendError(Component.literal(tr("Просмотр тиров отключён правилами мода.", "Tier lookups are disabled by the module policy.")));
                        return 0;
                    }
                    pendingName = name;
                    return 1;
                }))));
        // ChatScreen closes after executing a command. Open the viewer on the next tick.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingName == null) return;
            String name = pendingName; pendingName = null;
            if (client.player != null && BloodHelperClient.config().serverAllowsModule("otherTiers"))
                client.setScreen(new TierLookupScreen(name));
        });
    }
}
