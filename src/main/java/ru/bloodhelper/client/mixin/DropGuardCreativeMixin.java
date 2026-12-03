package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.DropGuardModule;

/** Creative overrides slotClicked and removes stacks before sending; guard that override first. */
@Mixin(CreativeModeInventoryScreen.class)
abstract class DropGuardCreativeMixin {
    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$guardCreativeSlot(Slot slot, int slotId, int button, ContainerInput type, CallbackInfo ci) {
        var screen = (CreativeModeInventoryScreen)(Object)this;
        if (ru.bloodhelper.client.modules.SlotLockModule.block(screen.getMenu(), slot, button, type) || DropGuardModule.blockContainerDrop(Minecraft.getInstance(), ((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)screen).getMenu(), slot, slotId, button, type)) ci.cancel();
    }
}
