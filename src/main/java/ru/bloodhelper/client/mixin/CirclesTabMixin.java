package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(PlayerTabOverlay.class)
public abstract class CirclesTabMixin {
    @Inject(method="getNameForDisplay",at=@At("RETURN"),cancellable=true)
    private void bloodhelper$circles(PlayerInfo info,CallbackInfoReturnable<Component> cir){cir.setReturnValue(ru.bloodhelper.client.circles.BloodstoneCircles.rewrite(cir.getReturnValue(),true));}
}
