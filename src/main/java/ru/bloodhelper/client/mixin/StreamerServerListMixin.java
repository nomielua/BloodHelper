package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.StreamerMode;

import static ru.bloodhelper.client.hud.HudStyle.tr;

@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class StreamerServerListMixin {
    @ModifyExpressionValue(method = "extractContent", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/multiplayer/ServerData;name:Ljava/lang/String;"))
    private String bloodhelper$maskName(String original) {
        return StreamerMode.hideServerAddress() ? tr("Скрытый сервер", "Hidden server") : original;
    }

    @ModifyExpressionValue(method = "extractContent", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/multiplayer/ServerData;motd:Lnet/minecraft/network/chat/Component;"))
    private Component bloodhelper$maskDescription(Component original) {
        return StreamerMode.hideServerAddress() ? Component.literal("Streamer Mode") : original;
    }

    @ModifyExpressionValue(method = "extractContent", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/gui/screens/multiplayer/ServerSelectionList$OnlineServerEntry;onlinePlayersTooltip:Ljava/util/List;"))
    private java.util.List<Component> bloodhelper$maskOnlinePlayers(java.util.List<Component> original) {
        return StreamerMode.hideNickname() ? java.util.List.of() : original;
    }
}
