/*
 * Zoomify-derived FOV composition, copyright isXander.
 * BLOODHELPER Java adaptation, 2026: Minecraft 26.1 Camera extraction hooks.
 * SPDX-License-Identifier: LGPL-3.0-or-later
 * Source: isXander/Zoomify f5f923279401eac8bbb6b7ac406c869f7377c7b2.
 */
package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.ZoomModule;

/** Applies zoom before Camera caches world and hand projections for this frame. */
@Mixin(Camera.class)
abstract class ZoomCameraMixin {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float bloodhelper$worldFov(float original) {
        return ZoomModule.scaleFov(original);
    }

    @ModifyReturnValue(method = "calculateHudFov", at = @At("RETURN"))
    private float bloodhelper$handFov(float original) {
        return BloodHelperClient.config().zoom.affectHandFov ? ZoomModule.scaleFov(original) : original;
    }
}
