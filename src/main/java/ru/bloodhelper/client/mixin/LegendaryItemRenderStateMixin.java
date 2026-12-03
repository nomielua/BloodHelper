package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.LegendarySizeModule;
import ru.bloodhelper.client.modules.LegendarySizeState;

@Mixin(ItemStackRenderState.class)
abstract class LegendaryItemRenderStateMixin implements LegendarySizeState {
    @Unique private String bloodhelper$weapon;
    @Unique private ItemDisplayContext bloodhelper$context;
    @Override public void bloodhelper$legendaryItem(String id, ItemDisplayContext context) {
        bloodhelper$weapon = id; bloodhelper$context = context;
    }
    @Override public float bloodhelper$legendaryScale() {
        return LegendarySizeModule.scale(bloodhelper$weapon, bloodhelper$context);
    }
    @Inject(method = "clear", at = @At("HEAD"))
    private void bloodhelper$clear(CallbackInfo ci) { bloodhelper$weapon = null; bloodhelper$context = null; }
    @WrapMethod(method = "submit")
    private void bloodhelper$scale(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, Operation<Void> original) {
        float scale = bloodhelper$legendaryScale();
        if (scale == 1) { original.call(pose, collector, light, overlay, outline); return; }
        pose.pushPose();
        try {
            pose.scale(scale, scale, scale);
            original.call(pose, collector, light, overlay, outline);
        } finally { pose.popPose(); }
    }
}
