package ru.bloodhelper.client.mixin;

// Adapted from Better Name Visibility, Copyright (c) 2022 Hoetty, MIT.
// See docs/licenses/BetterNameVisibility-MIT.txt and README_BetterNameVisibility.md.

import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.BetterNameVisibilityModule;

@Mixin(net.minecraft.client.renderer.SubmitNodeStorage.NameTagSubmit.class)
public abstract class BetterNameStyleMixin {
    @Shadow @Final private Matrix4f pose;
    @Shadow @Final private Component text;
    @Inject(method = "color", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$color(CallbackInfoReturnable<Integer> cir) {
        if (BetterNameVisibilityModule.active()) cir.setReturnValue(BetterNameVisibilityModule.settings().foreground());
    }
    @Inject(method = "backgroundColor", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$background(CallbackInfoReturnable<Integer> cir) {
        if (BetterNameVisibilityModule.active()) cir.setReturnValue(BetterNameVisibilityModule.settings().background());
    }
    @Inject(method = "lightCoords", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$light(CallbackInfoReturnable<Integer> cir) {
        if (BetterNameVisibilityModule.active() && BetterNameVisibilityModule.settings().fullbright)
            cir.setReturnValue(BetterNameVisibilityModule.FULL_BRIGHT);
    }
    @Inject(method = "pose", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$scale(CallbackInfoReturnable<Matrix4f> cir) {
        if (BetterNameVisibilityModule.active() && BetterNameVisibilityModule.settings().distantScale != 0)
            cir.setReturnValue(BetterNameVisibilityModule.scalePose(pose, BetterNameVisibilityModule.settings().distantScale));
    }
    @Inject(method = "text", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$text(CallbackInfoReturnable<Component> cir) {
        if (BetterNameVisibilityModule.active() && BetterNameVisibilityModule.settings().disableTeamColors)
            cir.setReturnValue(ru.bloodhelper.client.cosmetic.CosmeticNameplates.recolor(BetterNameVisibilityModule.withoutTeamColors(text)));
    }
}
