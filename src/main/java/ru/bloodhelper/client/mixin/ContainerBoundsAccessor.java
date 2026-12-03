package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(AbstractContainerScreen.class)
public interface ContainerBoundsAccessor {
    @org.spongepowered.asm.mixin.gen.Invoker("slotClicked")
    void bloodhelper$clickSlot(net.minecraft.world.inventory.Slot slot, int index, int button, net.minecraft.world.inventory.ContainerInput type);
    @Accessor("leftPos") int bloodhelper$left();
    @Accessor("topPos") int bloodhelper$top();
    @Accessor("imageWidth") int bloodhelper$width();
    @Accessor("imageHeight") int bloodhelper$height();
}
