package ru.bloodhelper.client.mixin;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ru.bloodhelper.client.compat.OptionalMixinHooks;
import ru.bloodhelper.client.modules.ZoomModule;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
public class FreeLookMouseMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void bloodhelper$click(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (window == net.minecraft.client.Minecraft.getInstance().getWindow().handle())
            ru.bloodhelper.client.modules.PlayerMetrics.click(info.button(), action);
    }
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), require = OptionalMixinHooks.REQUIRE)
    private void bloodhelper$mouseTurn(LocalPlayer player, double dx, double dy, Operation<Void> original) {
        // One composable wrapper for both modules; do not bypass another mod's turn operation.
        double scale = ZoomModule.sensitivityScale();
        dx *= scale;
        dy *= scale;
        if (!ru.bloodhelper.client.modules.FreeLookModule.turn(dx, dy)) original.call(player, dx, dy);
    }
}
