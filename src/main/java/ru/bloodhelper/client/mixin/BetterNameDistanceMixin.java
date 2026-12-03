package ru.bloodhelper.client.mixin;

// Adapted from Better Name Visibility, Copyright (c) 2022 Hoetty, MIT.
// See docs/licenses/BetterNameVisibility-MIT.txt and README_BetterNameVisibility.md.

import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import ru.bloodhelper.client.modules.BetterNameVisibilityModule;

@Mixin(EntityRenderer.class)
public abstract class BetterNameDistanceMixin {
    @ModifyConstant(method = "extractRenderState", constant = @Constant(doubleValue = 4096.0),
            require = 1)
    private double bloodhelper$nameDistance(double original) {
        return BetterNameVisibilityModule.active() && BetterNameVisibilityModule.settings().unlimitedDistance
                ? Double.MAX_VALUE : original;
    }
}
