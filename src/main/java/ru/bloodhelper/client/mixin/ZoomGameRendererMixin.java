/*
 * Zoomify-compatible return-value composition, adapted from isXander/Zoomify
 * f5f923279401eac8bbb6b7ac406c869f7377c7b2. Copyright isXander.
 * BLOODHELPER adaptation, 2026: world/hand FOV and relative view bobbing.
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.modules.ZoomModule;

@Mixin(GameRenderer.class)
abstract class ZoomGameRendererMixin {
    // 26.1 extracts the interpolated bob into camera state before rendering.
    @ModifyExpressionValue(method = "bobView", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;bob:F"))
    private float bloodhelper$relativeViewBobbing(float original) {
        return (float)(original * ZoomModule.bobbingScale());
    }

}
