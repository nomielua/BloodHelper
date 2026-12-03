package ru.bloodhelper.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.bloodhelper.client.modules.HudItemControlsModule;

/** Observe the actual HUD perspective (including water/zoom), without modifying it. */
@Mixin(GameRenderer.class)
abstract class HudItemControlsProjectionMixin {
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/CachedPerspectiveProjectionMatrixBuffer;getBuffer(IIF)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"), index = 2)
    private float bloodhelper$hudProjection(float fov) { HudItemControlsModule.hudFov = fov; return fov; }
}
