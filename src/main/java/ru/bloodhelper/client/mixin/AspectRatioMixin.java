package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.bloodhelper.client.config.ConfigStore;

/** Replace only the perspective aspect; vanilla FOV, clipping planes and other transforms survive. */
@Mixin(GameRenderer.class)
abstract class AspectRatioMixin {
    @ModifyArg(method = "getProjectionMatrix", at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix4f;perspective(FFFF)Lorg/joml/Matrix4f;"), index = 1)
    private float bloodhelper$aspect(float original) {
        return Minecraft.getInstance().level == null ? original : ru.bloodhelper.client.BloodHelperClient.config().aspectRatio.ratio(original);
    }
}
