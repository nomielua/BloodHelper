/*
 * Zoomify-compatible return-value composition, adapted from isXander/Zoomify
 * f5f923279401eac8bbb6b7ac406c869f7377c7b2. Copyright isXander.
 * BLOODHELPER adaptation, 2026: world/hand FOV and relative view bobbing.
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import ru.bloodhelper.client.BloodHelperClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.ZoomModule;

@Mixin(GameRenderer.class)
abstract class ZoomGameRendererMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float bloodhelper$zoomFov(float original, Camera camera, float partialTick, boolean worldProjection) {
        // RETURN injection with setReturnValue cancels even for an unchanged
        // value, skipping Zoomify's callback. This composes without early return.
        return worldProjection || BloodHelperClient.config().zoom.affectHandFov
                ? ZoomModule.scaleFov(original) : original;
    }
    // Same 1.21.11 injection point as Zoomify's GameRendererMixin.
    @ModifyExpressionValue(method = "bobView", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/ClientAvatarState;getInterpolatedBob(F)F"))
    private float bloodhelper$relativeViewBobbing(float original) {
        return (float)(original * ZoomModule.bobbingScale());
    }

}
