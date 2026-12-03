package ru.bloodhelper.client.mixin;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.WorldVisuals;

@Mixin(EnvironmentAttributeProbe.class)
abstract class WorldVisualEnvironmentMixin {
    @Shadow @Final private SpatialAttributeInterpolator biomeInterpolator;

    @ModifyReturnValue(method = "getValue", at = @At("RETURN"))
    private <T> T bloodhelper$cameraVisuals(T original, EnvironmentAttribute<T> attribute, float partialTick) {
        return WorldVisuals.cameraAttribute((EnvironmentAttributeProbe)(Object)this,
                attribute, partialTick, biomeInterpolator, original);
    }
}
