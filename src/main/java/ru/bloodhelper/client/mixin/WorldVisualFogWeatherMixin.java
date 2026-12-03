package ru.bloodhelper.client.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.WorldVisuals;

@Mixin(AtmosphericFogEnvironment.class)
abstract class WorldVisualFogWeatherMixin {
    @ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float bloodhelper$rainFog(float original, ClientLevel level) {
        return WorldVisuals.rain(level, original);
    }

    @ModifyExpressionValue(method = "updateRainFogState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float bloodhelper$rainFogDistance(float original, Camera camera, ClientLevel level) {
        return WorldVisuals.rain(level, original);
    }

    @ModifyExpressionValue(method = "getBaseColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getThunderLevel(F)F"))
    private float bloodhelper$thunderFog(float original, ClientLevel level) {
        return WorldVisuals.thunder(level, original);
    }
}
