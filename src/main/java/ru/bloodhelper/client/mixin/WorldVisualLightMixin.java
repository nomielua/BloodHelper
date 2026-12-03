package ru.bloodhelper.client.mixin;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.WorldVisuals;

/** Modify only the GPU lightmap's night-vision factor, preserving actual potion state and darkness. */
@Mixin(LightTexture.class)
abstract class WorldVisualLightMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean updateLightTexture;
    @Unique private float bloodhelper$lastBrightness = Float.NaN;

    /** BadOptimizations can skip lightmap ticks, and paused worlds do not tick at all. */
    @Inject(method = "updateLightTexture", at = @At("HEAD"))
    private void bloodhelper$refreshBrightness(float partialTick, CallbackInfo ci) {
        if (minecraft.level == null || minecraft.player == null) return;
        float strength = WorldVisuals.settings().fullBrightStrength();
        if (Float.compare(strength, bloodhelper$lastBrightness) != 0) {
            updateLightTexture = true;
            bloodhelper$lastBrightness = strength;
        }
    }

    @ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
            ordinal = 3), index = 0)
    private float bloodhelper$fullBright(float original) {
        return WorldVisuals.settings().nightVision(original);
    }
}
