package ru.bloodhelper.client.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.WorldVisuals;

@Mixin(ClientLevel.class)
abstract class WorldVisualTintMixin {
    @Inject(method = "getBlockTint", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$visualBiomePalette(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
        Integer color = WorldVisuals.blockTint(pos, resolver);
        if (color != null) cir.setReturnValue(color);
    }
}
