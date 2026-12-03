package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.DropGuardModule;

@Mixin(MultiPlayerGameMode.class)
abstract class DropGuardPlayerMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$guardHeldItem(LocalPlayer player, boolean wholeStack, CallbackInfo ci) {
        if (player == Minecraft.getInstance().player && (ru.bloodhelper.client.modules.SlotLockModule.selectedLocked() || DropGuardModule.blockSelectedDrop(Minecraft.getInstance(), wholeStack))) ci.cancel();
    }
}
