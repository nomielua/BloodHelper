package ru.bloodhelper.client.mixin;

// Evolution adaptation; see docs/licenses/README_Evolution.md.

import ru.bloodhelper.client.visuals.LootHighlight;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class LootColorMixin {
   @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
   private void bloodhelper$lootGlowColor(CallbackInfoReturnable<Integer> cir) {
      int c = LootHighlight.glowColor((Entity)(Object)this);
      if (c != 0) {
         cir.setReturnValue(c & 16777215);
      }
   }
}
