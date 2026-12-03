package ru.bloodhelper.client.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.DroppedItemFilter;

@Mixin(EntityRenderer.class)
public abstract class DroppedItemFilterMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$hideSelectedDrop(Entity entity, Frustum frustum, double x, double y, double z, float partialTick,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof ItemEntity item && DroppedItemFilter.hides(item.getItem())) cir.setReturnValue(false);
    }
}
