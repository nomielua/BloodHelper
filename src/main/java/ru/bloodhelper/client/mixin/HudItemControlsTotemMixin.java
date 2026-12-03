package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.HudItemControlsModule;

/** Alters the display animation only: server activation, particles and item use stay vanilla. */
@Mixin(ScreenEffectRenderer.class)
abstract class HudItemControlsTotemMixin {
    @Unique private boolean bloodhelper$custom;
    @Unique private int bloodhelper$duration = 40;
    @Inject(method = "renderItemActivationAnimation", at = @At("HEAD"))
    private void bloodhelper$state(net.minecraft.client.renderer.state.level.PlayerRenderState state, PoseStack pose,
            float partialTick, net.minecraft.client.renderer.SubmitNodeCollector collector, CallbackInfo ci) {
        bloodhelper$custom = state.itemActivation != null && state.itemActivation.item.is(Items.TOTEM_OF_UNDYING)
                && HudItemControlsModule.settings().totem.enabled;
        var mc = Minecraft.getInstance();
        bloodhelper$duration = state.itemActivation != null && state.itemActivation.item.is(Items.TOTEM_OF_UNDYING)
                && mc.player != null ? ((ru.bloodhelper.client.modules.TotemDurationState)mc.player.itemActivation()).bloodhelper$duration() : 40;
    }
    @Unique private boolean bloodhelper$customTotem() { return bloodhelper$custom; }
    @ModifyConstant(method = "renderItemActivationAnimation", constant = @Constant(intValue = 40))
    private int bloodhelper$elapsed(int original) { return bloodhelper$duration; }
    @ModifyConstant(method = "renderItemActivationAnimation", constant = @Constant(floatValue = 40f))
    private float bloodhelper$progress(float original) { return bloodhelper$duration; }
    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void bloodhelper$position(PoseStack pose, float x, float y, float z, Operation<Void> original) {
        if (bloodhelper$customTotem()) {
            var s = HudItemControlsModule.settings().totem; var window = Minecraft.getInstance().getWindow();
            // Use the actual HUD projection including zoom/water; depth varies along
            // the trajectory, so offset at the current z for a stable screen anchor.
            double halfHeight = -z * Math.tan(Math.toRadians(HudItemControlsModule.hudFov / 2));
            x += (float)((2 * s.x - 1) * halfHeight * window.getWidth() / Math.max(1.0, window.getHeight()));
            y += (float)((1 - 2 * s.y) * halfHeight);
        }
        original.call(pose, x, y, z);
    }
    @WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
    private void bloodhelper$size(PoseStack pose, float x, float y, float z, Operation<Void> original) {
        float scale = bloodhelper$customTotem() ? (float)HudItemControlsModule.settings().totem.scale : 1;
        original.call(pose, x * scale, y * scale, z * scale);
    }
}
