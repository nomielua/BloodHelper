package ru.bloodhelper.client.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.CooldownReadyModule;
import ru.bloodhelper.client.modules.CombatStateModule;

@Mixin(ItemCooldowns.class)
abstract class CooldownReadyMixin {
    @Unique private boolean bloodhelper$naturalCooldownTick;

    @Inject(method = "addCooldown(Lnet/minecraft/resources/Identifier;I)V", at = @At("RETURN"))
    private void bloodhelper$observeCooldown(Identifier group, int duration, CallbackInfo ci) {
        CooldownReadyModule.started((ItemCooldowns)(Object)this, group, duration);
        CombatStateModule.cooldownAdded((ItemCooldowns)(Object)this, group, duration);
    }

    @Inject(method = "removeCooldown", at = @At("HEAD"))
    private void bloodhelper$cancelCooldown(Identifier group, CallbackInfo ci) {
        CooldownReadyModule.cancelled((ItemCooldowns)(Object)this, group);
        CombatStateModule.cooldownRemoved((ItemCooldowns)(Object)this, group);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void bloodhelper$beginTick(CallbackInfo ci) { bloodhelper$naturalCooldownTick = true; }

    @Inject(method = "tick", at = @At("RETURN"))
    private void bloodhelper$endTick(CallbackInfo ci) { bloodhelper$naturalCooldownTick = false; }

    @Inject(method = "onCooldownEnded", at = @At("HEAD"))
    private void bloodhelper$naturalEnd(Identifier group, CallbackInfo ci) {
        if (bloodhelper$naturalCooldownTick)
            CooldownReadyModule.naturallyEnded((ItemCooldowns)(Object)this, group);
    }
}
