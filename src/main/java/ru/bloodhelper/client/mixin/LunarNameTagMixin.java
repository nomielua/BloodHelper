package ru.bloodhelper.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.OpponentCooldownRenderer;
import ru.bloodhelper.client.modules.LunarNameTags;

/** The replacement is scoped to players and to frames owned by our Lunar renderer. */
@Mixin(value = AvatarRenderer.class, priority = 1100)
public abstract class LunarNameTagMixin {
    @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void bloodhelper$lunarNames(AvatarRenderState state, PoseStack pose,
            SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state.entityType != EntityTypes.PLAYER || !LunarNameTags.ownsCurrentFrame()) return;
        // Keep the independent cooldown feature; its usual TAIL hook is skipped by cancellation.
        OpponentCooldownRenderer.submit(state, pose, collector, camera);
        ci.cancel();
    }
}
