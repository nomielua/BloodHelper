package ru.bloodhelper.client.mixin;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(EntityRenderer.class)
public class TierNametagMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void bloodhelper$tiers(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
        if (entity instanceof Player player && state.nameTag != null) {
            String name = player.getGameProfile().name();
            state.nameTag = ru.bloodhelper.client.tiers.TierDisplay.decorate(name,state.nameTag,false);
            var palette = ru.bloodhelper.client.cosmetic.CosmeticNames.palette(player.getUUID(), name,
                    ru.bloodhelper.client.modules.StreamerMode.hideNickname() || ru.bloodhelper.client.modules.StreamerMode.hideNametags());
            state.nameTag = ru.bloodhelper.client.circles.BloodstoneCircles.rewrite(state.nameTag,false);
            if (palette.isPresent()) state.nameTag = ru.bloodhelper.client.cosmetic.CosmeticNameText.color(state.nameTag,name,palette.get(),System.currentTimeMillis());
        }
    }
}
