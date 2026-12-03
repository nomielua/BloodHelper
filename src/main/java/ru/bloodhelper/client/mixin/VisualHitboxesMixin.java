package ru.bloodhelper.client.mixin;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(DebugRenderer.class)
public class VisualHitboxesMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void bloodhelper$hitboxes(Frustum frustum, double x, double y, double z, float partial, CallbackInfo ci) {
        ru.bloodhelper.client.modules.VisualHitboxes.render(frustum, partial);
    }
}
