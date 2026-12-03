package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.StreamerMode;

@Mixin(ChatComponent.class)
public abstract class StreamerChatMixin {
    @Inject(method = "isChatHidden", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$hideChat(CallbackInfoReturnable<Boolean> callback) {
        if (StreamerMode.hideChat()) callback.setReturnValue(true);
    }
}
