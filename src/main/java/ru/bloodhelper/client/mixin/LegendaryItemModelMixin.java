package ru.bloodhelper.client.mixin;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.LegendarySizeModule;
import ru.bloodhelper.client.modules.LegendarySizeState;

@Mixin(ItemModelResolver.class)
abstract class LegendaryItemModelMixin {
    @Inject(method = "updateForTopItem", at = @At("TAIL"))
    private void bloodhelper$identify(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
                                      Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        ((LegendarySizeState)state).bloodhelper$legendaryItem(
                context.firstPerson() ? LegendarySizeModule.identifyForHand(stack) : null, context);
    }
}
