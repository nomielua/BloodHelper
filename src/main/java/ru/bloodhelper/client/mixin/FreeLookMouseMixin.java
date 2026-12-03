package ru.bloodhelper.client.mixin;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
public class FreeLookMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void bloodhelper$click(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (window == net.minecraft.client.Minecraft.getInstance().getWindow().handle())
            ru.bloodhelper.client.modules.PlayerMetrics.click(info.button(), action);
    }
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), require = ru.bloodhelper.client.compat.OptionalMixinHooks.REQUIRE)
    private void bloodhelper$freeLook(LocalPlayer player, double dx, double dy) {
        if (!ru.bloodhelper.client.modules.FreeLookModule.turn(dx, dy)) player.turn(dx, dy);
    }
}
