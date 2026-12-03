package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.StreamerMode;

@Mixin(ChatComponent.class)
public abstract class StreamerChatMixin {
    @Inject(method = {"extractRenderState", "captureClickableText"}, at = @At("HEAD"), cancellable = true)
    private void bloodhelper$hideChat(CallbackInfo callback) {
        if (StreamerMode.hideChat()) callback.cancel();
    }
}
