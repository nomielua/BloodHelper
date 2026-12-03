package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.ReGlassGui;
@Mixin(AbstractContainerScreen.class)
public abstract class ReGlassContainerMixin {
    @Inject(method="renderBackground",at=@At("HEAD"))
    private void bloodhelper$containerFrame(GuiGraphics g,int mouseX,int mouseY,float delta,CallbackInfo ci) { ReGlassGui.beginContainer(); }
    @Inject(method="renderSlot",at=@At("HEAD"))
    private void bloodhelper$slot(GuiGraphics g,Slot slot,int offsetX,int offsetY,CallbackInfo ci) { ReGlassGui.slot(g,slot); }
    @ModifyArg(method="renderLabels",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),index=4)
    private int bloodhelper$label(int color) { return ReGlassGui.labelColor(color); }
}
