package ru.bloodhelper.client.mixin;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.bloodhelper.client.config.ConfigStore;
/** The camera owns both rendered and culling world projections; GUI projection is separate. */
@Mixin(Camera.class)
abstract class AspectRatioMixin {
    @ModifyArgs(method = "setupPerspective", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/Projection;setupPerspective(FFFFF)V"))
    private void bloodhelper$aspect(Args args) {
        float width = args.get(3), height = args.get(4);
        if (height > 0) args.set(3, ru.bloodhelper.client.BloodHelperClient.config().aspectRatio.ratio(width / height) * height);
    }
}
