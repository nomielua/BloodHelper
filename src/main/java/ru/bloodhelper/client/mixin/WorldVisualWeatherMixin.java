package ru.bloodhelper.client.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.WorldVisuals;

@Mixin(WeatherEffectRenderer.class)
abstract class WorldVisualWeatherMixin {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"))
    private float bloodhelper$rainColumns(float original, Level level) {
        return WorldVisuals.rain(level, original);
    }

    @ModifyExpressionValue(method = "tickRainParticles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float bloodhelper$rainSplashes(float original, ClientLevel level) {
        return WorldVisuals.rain(level, original);
    }

    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation bloodhelper$precipitationTexture(Biome.Precipitation original, Level level, BlockPos pos) {
        var replacement = WorldVisuals.precipitation(level, pos);
        return replacement == null ? original : replacement;
    }
}
