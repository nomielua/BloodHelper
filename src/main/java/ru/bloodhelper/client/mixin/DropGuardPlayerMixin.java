package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.DropGuardModule;

@Mixin(LocalPlayer.class)
abstract class DropGuardPlayerMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$guardHeldItem(boolean wholeStack, CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this == Minecraft.getInstance().player && (ru.bloodhelper.client.modules.SlotLockModule.selectedLocked()
                || DropGuardModule.blockSelectedDrop(Minecraft.getInstance(), wholeStack)))
            cir.setReturnValue(false);
    }
}
