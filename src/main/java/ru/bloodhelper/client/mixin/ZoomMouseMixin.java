package ru.bloodhelper.client.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.ZoomModule;

@Mixin(MouseHandler.class)
abstract class ZoomMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$zoomMousePress(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (ZoomModule.mouseAction(Minecraft.getInstance(), window, info, action)) ci.cancel();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (ZoomModule.scroll(Minecraft.getInstance(), window, vertical)) ci.cancel();
    }

    // Final sensitivity is composed with FreeLook in FreeLookMouseMixin.
}
