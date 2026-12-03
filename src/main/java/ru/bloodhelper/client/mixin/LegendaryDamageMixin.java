package ru.bloodhelper.client.mixin;

// Evolution adaptation; see docs/licenses/README_Evolution.md.

import ru.bloodhelper.client.visuals.AbilityTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LegendaryDamageMixin {
   @Inject(method = "handleDamageEvent", at = @At("HEAD"))
   private void bloodhelper$onDamage(DamageSource source, CallbackInfo ci) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (self.level().isClientSide()) {
         AbilityTracker.onDamage(self, source);
         ru.bloodhelper.client.skins.VeritiAnimation.damage(self, source);
         ru.bloodhelper.client.modules.PlayerMetrics.damage(self, source);
      }
   }
}
