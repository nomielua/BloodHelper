package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.HudItemControlsModule;

@Mixin(Gui.class)
abstract class HudItemControlsGuiMixin {
    @Shadow private Component title;
    @Shadow private Component subtitle;
    @Shadow private Component overlayMessageString;
    @Inject(method = "renderItemHotbar", at = @At("TAIL"))
    private void bloodhelper$hotbar(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) { HudItemControlsModule.renderHotbar(g); }
    @Inject(method = "renderPlayerHealth", at = @At("TAIL"))
    private void bloodhelper$health(GuiGraphics g, CallbackInfo ci) { HudItemControlsModule.renderHealth(g); }
    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$replaceHearts(GuiGraphics g, Player player, int x, int y, int spacing, int offset, float maxHealth,
                                          int health, int displayHealth, int absorption, boolean blink, CallbackInfo ci) {
        if (HudItemControlsModule.replacesHearts()) ci.cancel();
    }
    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$scoreboard(GuiGraphics g, Objective objective, CallbackInfo ci) {
        if (HudItemControlsModule.settings().scoreboard.enabled) { HudItemControlsModule.renderScoreboard(g, objective); ci.cancel(); }
    }
    @WrapMethod(method = "renderTitle")
    private void bloodhelper$title(GuiGraphics g, DeltaTracker delta, Operation<Void> original) {
        var s = HudItemControlsModule.settings().titles;
        if (!s.enabled) { original.call(g, delta); return; }
        g.pose().pushMatrix();
        try {
            var font = Minecraft.getInstance().font;
            int width = Math.max(title == null ? 1 : font.width(title) * 4, subtitle == null ? 1 : font.width(subtitle) * 2);
            HudItemControlsModule.transform(g, s, g.guiWidth() / 2, g.guiHeight() / 2, -width / 2f, -40, width, subtitle == null ? 36 : 68);
            original.call(g, delta);
        }
        finally { g.pose().popMatrix(); }
    }
    @WrapMethod(method = "renderOverlayMessage")
    private void bloodhelper$actionbar(GuiGraphics g, DeltaTracker delta, Operation<Void> original) {
        var s = HudItemControlsModule.settings().actionbar;
        if (!s.enabled) { original.call(g, delta); return; }
        g.pose().pushMatrix();
        try {
            int width = overlayMessageString == null ? 1 : Minecraft.getInstance().font.width(overlayMessageString);
            HudItemControlsModule.transform(g, s, g.guiWidth() / 2, g.guiHeight() - 68, -width / 2f, -4, width, 9);
            original.call(g, delta);
        }
        finally { g.pose().popMatrix(); }
    }
}
