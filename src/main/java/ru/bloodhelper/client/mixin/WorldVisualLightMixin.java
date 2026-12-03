package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.WorldVisuals;

/** Only the extracted lightmap changes; native effects, gamma and world lighting stay intact. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class WorldVisualLightMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean needsUpdate;
    @Unique private float bloodhelper$lastBrightness = Float.NaN;

    /** Refresh on a toggle or slider change even while paused or when a mod skips lightmap ticks. */
    @Inject(method = "extract", at = @At("HEAD"))
    private void bloodhelper$refreshBrightness(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        if (minecraft.level == null || minecraft.player == null) return;
        float strength = WorldVisuals.settings().fullBrightStrength();
        if (Float.compare(strength, bloodhelper$lastBrightness) != 0) {
            needsUpdate = true;
            bloodhelper$lastBrightness = strength;
        }
    }

    @Inject(method = "extract", at = @At("TAIL"))
    private void bloodhelper$fullBright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        var settings = WorldVisuals.settings();
        if (!state.needsUpdate || settings.fullBrightStrength() <= 0) return;
        // Native NIGHT_VISION_COLOR can be dark or tinted, so it is not a fullbright light source.
        var ambient = state.ambientColor;
        state.ambientColor = new Vector3f(settings.ambientLight(ambient.x()),
                settings.ambientLight(ambient.y()), settings.ambientLight(ambient.z()));
    }
}
