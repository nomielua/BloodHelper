package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.CrosshairRenderer;

@Mixin(Hud.class)
public abstract class CrosshairMixin {
    @WrapOperation(method="extractCrosshair",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",ordinal=0),require=ru.bloodhelper.client.compat.OptionalMixinHooks.REQUIRE)
    private void bloodhelper$crosshair(GuiGraphicsExtractor graphics,RenderPipeline pipeline,Identifier sprite,int x,int y,int width,int height,Operation<Void> original){
        if(CrosshairRenderer.enabled())CrosshairRenderer.render(graphics);
        else original.call(graphics,pipeline,sprite,x,y,width,height);
    }
    @ModifyExpressionValue(method="extractCrosshair",at=@At(value="INVOKE",target="Lnet/minecraft/client/CameraType;isFirstPerson()Z"),require=ru.bloodhelper.client.compat.OptionalMixinHooks.REQUIRE)
    private boolean bloodhelper$thirdPerson(boolean firstPerson){return firstPerson||CrosshairRenderer.showInF5();}
}
