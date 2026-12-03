package ru.bloodhelper.client.mixin;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.WorldVisuals;
/** The native visual-only rain splash/sound update moved into ClientLevel in 26.2. */
@Mixin(ClientLevel.class)
abstract class WorldVisualWeatherParticlesMixin {
    @ModifyExpressionValue(method="tickWeatherEffects",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float bloodhelper$rainSplashes(float original){return WorldVisuals.rain((ClientLevel)(Object)this,original);}
    @WrapOperation(method="tickWeatherEffects",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation bloodhelper$splashType(ClientLevel level,BlockPos pos,Operation<Biome.Precipitation> original){
        var replacement=WorldVisuals.precipitation(level,pos);return replacement==null?original.call(level,pos):replacement;
    }
}
