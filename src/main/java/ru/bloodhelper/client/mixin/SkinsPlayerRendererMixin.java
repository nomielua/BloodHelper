package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.skins.SkinsRenderer;

@Mixin(LivingEntityRenderer.class)
abstract class SkinsPlayerRendererMixin {
    @Shadow protected EntityModel<?> model;

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void bloodhelper$skin(SubmitNodeCollector collector, Model<?> model, Object state, PoseStack poses, RenderType type,
                                 int light, int overlay, int tint, TextureAtlasSprite sprite, int outline,
                                 ModelFeatureRenderer.CrumblingOverlay crumbling, Operation<Void> original) {
        var mesh = SkinsRenderer.selected(state);
        if (mesh != null && model instanceof PlayerModel playerModel)
            SkinsRenderer.submit(mesh, (AvatarRenderState) state, playerModel, poses, collector, light, overlay, tint, outline);
        else original.call(collector, model, state, poses, type, light, overlay, tint, sprite, outline, crumbling);
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private void bloodhelper$skinLayers(RenderLayer<?, ?> layer, PoseStack poses, SubmitNodeCollector collector, int light,
                                       EntityRenderState state, float yaw, float pitch, Operation<Void> original) {
        // Armor, cape, ears and stuck projectiles would intersect a non-humanoid costume.
        if (!(model instanceof PlayerModel) || SkinsRenderer.selected(state) == null
                || layer instanceof ItemInHandLayer<?, ?> && SkinsRenderer.heldItems(state))
            original.call(layer, poses, collector, light, state, yaw, pitch);
    }
}
