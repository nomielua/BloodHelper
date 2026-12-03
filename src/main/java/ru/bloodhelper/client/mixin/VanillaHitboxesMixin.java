package ru.bloodhelper.client.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Prevent duplicate vanilla geometry immediately, including between tick and render. */
@Mixin(net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer.class)
abstract class VanillaHitboxesMixin {
    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$replaceVanilla(CallbackInfo ci) {
        if (ru.bloodhelper.client.BloodHelperClient.config().hitboxes.enabled) ci.cancel();
    }
}
