package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(PlayerTabOverlay.class)
public class TierTabMixin {
    @org.spongepowered.asm.mixin.Unique private final ru.bloodhelper.client.cosmetic.CosmeticTabCache bloodhelper$painted = new ru.bloodhelper.client.cosmetic.CosmeticTabCache();
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z"))
    private boolean bloodhelper$heads(boolean alreadyVisible) {
        return ru.bloodhelper.client.modules.HeadsModule.tabHeads(alreadyVisible);
    }
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void bloodhelper$tiers(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        Component display = cir.getReturnValue();
        if (ru.bloodhelper.client.policy.ClientControlPolicy.enabled()) {
            var profile = info.getProfile();
            var color = ru.bloodhelper.client.cosmetic.CosmeticNames.palette(profile.id(), profile.name(),
                    ru.bloodhelper.client.modules.StreamerMode.hideNickname() || ru.bloodhelper.client.modules.StreamerMode.hideNametags());
            if(color.isPresent())display=bloodhelper$painted.color(info,display,profile.name(),color.get(),System.nanoTime()/1_000_000L);
        }
        cir.setReturnValue(ru.bloodhelper.client.tiers.TierDisplay.decorate(info.getProfile().name(),display,true));
    }
}
