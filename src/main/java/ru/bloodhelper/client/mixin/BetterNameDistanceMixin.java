package ru.bloodhelper.client.mixin;

// Adapted from Better Name Visibility, Copyright (c) 2022 Hoetty, MIT.
// See docs/licenses/BetterNameVisibility-MIT.txt and README_BetterNameVisibility.md.

import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.bloodhelper.client.modules.BetterNameVisibilityModule;

@Mixin(EntityRenderer.class)
public abstract class BetterNameDistanceMixin {
    @ModifyVariable(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
            at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private double bloodhelper$nameDistance(double original) {
        return BetterNameVisibilityModule.active() && BetterNameVisibilityModule.settings().unlimitedDistance
                ? Double.MAX_VALUE : original;
    }
}
