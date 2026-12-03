package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.DeathRecapModule;
import ru.bloodhelper.client.modules.DeathScreenshotModule;
import ru.bloodhelper.client.modules.CombatTimelineModule;

@Mixin(ClientPacketListener.class)
public abstract class DeathRecapMixin {
    // TAIL executes after vanilla has moved processing onto the client thread.
    @Inject(method = "handlePlayerCombatKill", at = @At("TAIL"))
    private void bloodhelper$ownDeathMessage(ClientboundPlayerCombatKillPacket packet, CallbackInfo callback) {
        DeathScreenshotModule.tick(Minecraft.getInstance());
        DeathRecapModule.receiveDeathMessage(packet.playerId(), packet.message());
    }

    // Observe vanilla's applied health immediately: an instant respawn can replace the player before END_CLIENT_TICK.
    @Inject(method = "handleSetHealth", at = @At("TAIL"))
    private void bloodhelper$observeDeathHealth(ClientboundSetHealthPacket packet, CallbackInfo callback) {
        var settings = BloodHelperClient.config();
        if (settings.deathScreenshot.enabled || settings.deathRecap.enabled)
            DeathRecapModule.tick(Minecraft.getInstance());
    }

    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void bloodhelper$observeOwnTotem(ClientboundEntityEventPacket packet, CallbackInfo callback) {
        if (BloodHelperClient.config().deathRecap.enabled && BloodHelperClient.config().combatTimeline.enabled)
            CombatTimelineModule.receiveStatus(Minecraft.getInstance(), packet);
    }

    @Inject(method = "handleUpdateMobEffect", at = @At("TAIL"))
    private void bloodhelper$observeOwnEffect(ClientboundUpdateMobEffectPacket packet, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (BloodHelperClient.config().deathRecap.enabled && BloodHelperClient.config().combatTimeline.enabled
                && client.player != null && packet.getEntityId() == client.player.getId())
            CombatTimelineModule.effectsChanged(client, false);
    }

    @Inject(method = "handleRemoveMobEffect", at = @At("TAIL"))
    private void bloodhelper$observeOwnEffectRemoval(ClientboundRemoveMobEffectPacket packet, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (BloodHelperClient.config().deathRecap.enabled && BloodHelperClient.config().combatTimeline.enabled
                && client.player != null && packet.entityId() == client.player.getId())
            CombatTimelineModule.effectsChanged(client, true);
    }
}
