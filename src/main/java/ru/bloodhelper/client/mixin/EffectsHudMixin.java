package ru.bloodhelper.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.BloodHelperClient;

@Mixin(Hud.class)
public abstract class EffectsHudMixin {
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$effects(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        var c = BloodHelperClient.config();
        if (c.effects.enabled && c.effects.showHud && c.effects.hideVanilla) ci.cancel();
    }
}
