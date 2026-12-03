package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.bloodhelper.client.modules.ShulkerPreview;

@Mixin(GuiGraphics.class)
public abstract class ShulkerPreviewMixin {
    @ModifyArgs(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;)V"))
    private void bloodhelper$shulkerContents(Args args, Font font, ItemStack stack, int mouseX, int mouseY) {
        GuiGraphics graphics = (GuiGraphics)(Object)this;
        args.set(2, ShulkerPreview.forTooltip(stack, args.get(2), graphics.guiWidth(), graphics.guiHeight()));
    }
}
