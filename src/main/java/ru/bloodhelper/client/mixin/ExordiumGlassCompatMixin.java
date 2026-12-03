package ru.bloodhelper.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.config.ConfigStore;

/**
 * Exordium's shared HUD cache redirects the main target to a transparent texture.
 * Glass needs the composed scene every frame, including lower GUI layers. Use
 * Exordium's normal uncached path for this material, as it already does in chat.
 * Its saved settings and its caching for other materials remain untouched.
 */
@Pseudo
@Mixin(targets = "dev.tr7zw.exordium.components.BufferInstance", remap = false)
public abstract class ExordiumGlassCompatMixin {
    @Unique private boolean bloodhelper$glassCompatibilityReported;

    // Optional: no runtime dependency on Exordium; older implementations may lack this method.
    @Inject(method = "enabled()Z", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void bloodhelper$liveGlass(CallbackInfoReturnable<Boolean> callback) {
        if (!ru.bloodhelper.client.hud.HudRenderPlan.requiresLiveHud(ru.bloodhelper.client.BloodHelperClient.config())) return;
        callback.setReturnValue(false);
        if (!bloodhelper$glassCompatibilityReported) {
            bloodhelper$glassCompatibilityReported = true;
            org.slf4j.LoggerFactory.getLogger("BloodHelper/LiquidGlass").info(
                    "Using live HUD rendering for Liquid Glass with Exordium; its transparent HUD cache cannot provide the scene background");
        }
    }
}
