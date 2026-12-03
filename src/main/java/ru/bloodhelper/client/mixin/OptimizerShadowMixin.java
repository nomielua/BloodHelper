package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.OptimizerModule;

@Mixin(EntityRenderer.class)
public abstract class OptimizerShadowMixin {
    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$entityShadow(EntityRenderState state, Minecraft client, Level level, CallbackInfo ci) {
        if (OptimizerModule.disableEntityShadows()) {
            state.shadowPieces.clear();
            ci.cancel();
        }
    }
}
