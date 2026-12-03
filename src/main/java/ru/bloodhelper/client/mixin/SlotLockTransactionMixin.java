package ru.bloodhelper.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.SlotLockModule;
@Mixin(MultiPlayerGameMode.class)
abstract class SlotLockTransactionMixin {
    @Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$lockTransaction(int menuId, int slotId, int button, ContainerInput type, Player player, CallbackInfo ci) {
        if (player != Minecraft.getInstance().player || menuId != player.containerMenu.containerId) return;
        var menu = player.containerMenu;
        Slot slot = slotId >= 0 && slotId < menu.slots.size() ? menu.getSlot(slotId) : null;
        if (SlotLockModule.block(menu, slot, button, type)) ci.cancel();
    }
}
