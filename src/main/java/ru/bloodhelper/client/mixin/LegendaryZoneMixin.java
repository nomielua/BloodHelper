package ru.bloodhelper.client.mixin;

// Evolution adaptation; see docs/licenses/README_Evolution.md.

import ru.bloodhelper.client.visuals.ZoneTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public class LegendaryZoneMixin {
   @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
   private void bloodhelper$blockChanged(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
      ZoneTracker.onBlock(pos, state);
   }
}
