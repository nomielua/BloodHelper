package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.DropGuardModule;

@Mixin(AbstractContainerScreen.class)
abstract class DropGuardContainerMixin {
    @Shadow @Final protected AbstractContainerMenu menu;
    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$guardSlot(Slot slot, int slotId, int button, ContainerInput type, CallbackInfo ci) {
        if (ru.bloodhelper.client.modules.SlotLockModule.block(menu, slot, button, type) || DropGuardModule.blockContainerDrop(Minecraft.getInstance(), menu, slot, slotId, button, type)) ci.cancel();
    }
}
