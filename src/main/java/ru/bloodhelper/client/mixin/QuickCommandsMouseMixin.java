package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.QuickCommandsModule;

@Mixin(MouseHandler.class)
abstract class QuickCommandsMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$wheelPress(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (QuickCommandsModule.mousePress(Minecraft.getInstance(), window, info, action)) ci.cancel();
    }
}
