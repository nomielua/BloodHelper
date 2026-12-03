package ru.bloodhelper.client.mixin;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
public abstract class WaypointProjectionMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void bloodhelper$capture(CallbackInfo ci, @Local(argsOnly=true) net.minecraft.client.renderer.state.level.CameraRenderState source) {
        ru.bloodhelper.client.visuals.WorldProjection.capture(source, source.viewRotationMatrix, source.projectionMatrix);
    }
}
