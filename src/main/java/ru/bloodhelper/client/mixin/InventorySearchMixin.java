package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.InventorySearch;
@Mixin(AbstractContainerScreen.class)
public abstract class InventorySearchMixin {
    @Inject(method="renderSlot", at=@At("TAIL"))
    private void bloodhelper$searchSlot(GuiGraphics g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        InventorySearch.slot(g,slot);
        ru.bloodhelper.client.modules.SlotLockModule.renderSlot(g,slot);
    }
}
