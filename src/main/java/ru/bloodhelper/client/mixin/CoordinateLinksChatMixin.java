package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.CoordinateLinksModule;

@Mixin(ChatScreen.class)
public abstract class CoordinateLinksChatMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void bloodhelper$refreshNicknameLinks(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        ((ru.bloodhelper.client.modules.ChatNicknameRefresh)net.minecraft.client.Minecraft.getInstance().gui.hud.getChat()).bloodhelper$refreshNicknameLinks();
    }
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$localCoordinateLink(Style style, boolean insertion, CallbackInfoReturnable<Boolean> callback) {
        if (ru.bloodhelper.client.access.StaffAccess.clicked(style, insertion)) { callback.setReturnValue(true); return; }
        if (ru.bloodhelper.client.modules.ScreenshotActions.clicked(style, insertion, (ChatScreen)(Object)this)) { callback.setReturnValue(true); return; }
        if (CoordinateLinksModule.clicked(style, insertion, (ChatScreen)(Object)this)) callback.setReturnValue(true);
    }
}
