package ru.bloodhelper.client.mixin;

import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.OptimizerModule;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class OptimizerGrassMixin {
    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$grassGeometry(CallbackInfoReturnable<RenderShape> cir) {
        if (OptimizerModule.hideGrass(((BlockBehaviour.BlockStateBase)(Object)this).getBlock()))
            cir.setReturnValue(RenderShape.INVISIBLE);
    }
}
