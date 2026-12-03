package ru.bloodhelper.client.mixin;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.WorldVisuals;
/** Replace only weather-renderer queries, preserving world/gameplay weather values. */
@Mixin(WeatherEffectRenderer.class)
abstract class WorldVisualWeatherMixin {
    @ModifyExpressionValue(method="extractRenderState",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float bloodhelper$rainColumns(float original,ClientLevel level){return WorldVisuals.rain(level,original);}
    @WrapOperation(method="extractRenderState",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation bloodhelper$precipitation(ClientLevel level,BlockPos pos,Operation<Biome.Precipitation> original){
        var replacement=WorldVisuals.precipitation(level,pos);return replacement==null?original.call(level,pos):replacement;
    }
}
