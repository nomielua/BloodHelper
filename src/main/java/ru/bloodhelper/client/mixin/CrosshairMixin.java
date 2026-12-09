package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.CrosshairRenderer;

@Mixin(Gui.class)
public abstract class CrosshairMixin {
    @WrapOperation(method="renderCrosshair",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),require=ru.bloodhelper.client.compat.OptionalMixinHooks.REQUIRE)
    private void bloodhelper$crosshair(GuiGraphics graphics,RenderPipeline pipeline,Identifier sprite,int x,int y,int width,int height,Operation<Void> original){
        // Lunar may insert additional sprites before the crosshair; never replace them or the attack indicator.
        if(sprite.equals(Identifier.withDefaultNamespace("hud/crosshair"))&&CrosshairRenderer.enabled())CrosshairRenderer.render(graphics);
        else original.call(graphics,pipeline,sprite,x,y,width,height);
    }
    @ModifyExpressionValue(method="renderCrosshair",at=@At(value="INVOKE",target="Lnet/minecraft/client/CameraType;isFirstPerson()Z"),require=ru.bloodhelper.client.compat.OptionalMixinHooks.REQUIRE)
    private boolean bloodhelper$thirdPerson(boolean firstPerson){return firstPerson||CrosshairRenderer.showInF5();}
}
