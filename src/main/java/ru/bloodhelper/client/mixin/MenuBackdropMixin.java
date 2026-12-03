package ru.bloodhelper.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.MenuBackdrop;

/** Runs our two-pass backdrop at Minecraft's existing HUD/menu execution boundary. */
@Mixin(GameRenderer.class)
public abstract class MenuBackdropMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void bloodhelper$beginBackdropFrame(DeltaTracker delta, boolean renderLevel, CallbackInfo ci) {
        ru.bloodhelper.client.policy.RemoteModulePolicy.beginFrame();
        MenuBackdrop.beginFrame();
        ru.bloodhelper.client.gui.LiquidGlass.beginExtraction();
    }

    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$blurCompletedHud(CallbackInfo ci) {
        if (ru.bloodhelper.client.gui.ReGlassGui.active() || MenuBackdrop.processBlur()) ci.cancel();
    }
}
