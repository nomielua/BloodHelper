package ru.bloodhelper.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.hud.WorldWaypoints;

@Mixin(LevelRenderer.class)
public abstract class WaypointProjectionMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void bloodhelper$waypointProjection(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean outline,
            Camera camera, Matrix4f view, Matrix4f projection, Matrix4f cullingProjection,
            GpuBufferSlice fog, Vector4f fogColor, boolean sky, CallbackInfo ci) {
        if (ru.bloodhelper.client.compat.BuildDistribution.LUNAR_CLIENT)
            ru.bloodhelper.client.modules.LunarNameTags.beginFrame();
        WorldWaypoints.capture(camera, view, projection);
        ru.bloodhelper.client.visuals.WorldProjection.capture(camera, view, projection);
    }
}
