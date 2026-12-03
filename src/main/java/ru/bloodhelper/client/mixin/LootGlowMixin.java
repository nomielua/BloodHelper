package ru.bloodhelper.client.mixin;

// Evolution adaptation; see docs/licenses/README_Evolution.md.

import ru.bloodhelper.client.visuals.LootHighlight;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class LootGlowMixin {
   @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
   private void bloodhelper$lootGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
      if (LootHighlight.glowColor(entity) != 0) {
         cir.setReturnValue(true);
      }
   }
}
