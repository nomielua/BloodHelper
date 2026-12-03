package ru.bloodhelper.client.mixin;

// Adapted from Better Name Visibility, Copyright (c) 2022 Hoetty, MIT.
// See docs/licenses/BetterNameVisibility-MIT.txt and README_BetterNameVisibility.md.

import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.bloodhelper.client.modules.BetterNameVisibilityModule;

@Mixin(SubmitNodeCollection.class)
public abstract class BetterNameStyleMixin {
    // 26.3 shares its text renderer with signs and other world text; scope changes to name tags only.
    @ModifyArgs(method = "submitNameTag", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;nameTag(Lorg/joml/Matrix4f;FFLnet/minecraft/util/FormattedCharSequence;IIILnet/minecraft/client/gui/Font$DisplayMode;)Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Submit;"))
    private void bloodhelper$nameStyle(Args args) {
        if (!BetterNameVisibilityModule.active()) return;
        var settings = BetterNameVisibilityModule.settings();
        args.set(5, settings.foreground()); args.set(6, settings.background());
        if (settings.fullbright) args.set(4, BetterNameVisibilityModule.FULL_BRIGHT);
        if (settings.disableTeamColors) args.set(3, ru.bloodhelper.client.cosmetic.CosmeticNameplates.recolor(ru.bloodhelper.client.cosmetic.CosmeticNameplates.recolor(BetterNameVisibilityModule.withoutTeamColors((FormattedCharSequence)args.get(3)))));
        if (settings.distantScale != 0) args.set(0, BetterNameVisibilityModule.scalePose((Matrix4f)args.get(0), settings.distantScale));
    }
}
