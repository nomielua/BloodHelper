package ru.bloodhelper.client.mixin;
import net.minecraft.client.player.ItemActivation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.*;
@Mixin(ItemActivation.class)
abstract class HudItemControlsActivationMixin implements TotemDurationState {
    @Shadow private int ticks;
    @Unique private int bloodhelper$duration = 40;
    @Inject(method="activate",at=@At("TAIL"))
    private void bloodhelper$activate(ItemStack item, RandomSource random, CallbackInfo ci) {
        var s=HudItemControlsModule.settings().totem;
        bloodhelper$duration=s.enabled && item.is(Items.TOTEM_OF_UNDYING)?s.durationTicks:40;
        ticks=bloodhelper$duration;
    }
    @Override public int bloodhelper$duration(){return bloodhelper$duration;}
}
