package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.LegendarySoundVolume;

import java.util.Map;

@Mixin(SoundEngine.class)
public abstract class LegendarySoundVolumeMixin {
    @Shadow private boolean loaded;
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow protected abstract float calculateVolume(SoundInstance sound);
    @Unique private LegendarySoundVolume.Snapshot bloodhelper$appliedGains = LegendarySoundVolume.snapshot();

    /** play uses the float overload directly; changing getVolume would also change attenuation distance. */
    // Modify only the result: this also composes with other sound mods and avoids
    // Redirect.at's changed annotation shape in older MixinExtras loaders.
    @ModifyExpressionValue(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float bloodhelper$initialGain(float vanillaGain, SoundInstance sound) {
        return LegendarySoundVolume.active() ? LegendarySoundVolume.scale(vanillaGain, sound.getIdentifier(),
                sound.getSound() == null ? null : sound.getSound().getLocation()) : vanillaGain;
    }

    /** Vanilla tickable sounds and category/master slider refreshes use the instance overload. */
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void bloodhelper$updatedGain(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (LegendarySoundVolume.active())
            cir.setReturnValue(LegendarySoundVolume.scale(cir.getReturnValueF(), sound.getIdentifier(),
                    sound.getSound() == null ? null : sound.getSound().getLocation()));
    }

    /** One traversal per effective settings change; the explicit global scalar also covers uncatalogued sounds. */
    @Inject(method = "tick(Z)V", at = @At("TAIL"))
    private void bloodhelper$refreshPlaying(boolean paused, CallbackInfo ci) {
        LegendarySoundVolume.Snapshot next = LegendarySoundVolume.snapshot();
        LegendarySoundVolume.Snapshot previous = bloodhelper$appliedGains;
        if (next == previous) return;
        bloodhelper$appliedGains = next;
        if (!loaded || instanceToChannel.isEmpty()) return;
        for (var entry : instanceToChannel.entrySet()) {
            SoundInstance sound = entry.getKey();
            var id = sound.getIdentifier();
            var file = sound.getSound() == null ? null : sound.getSound().getLocation();
            if (previous.multiplier(id, file) == next.multiplier(id, file)) continue;
            float gain = calculateVolume(sound);
            // ChannelHandle owns the serial audio executor and ignores already-released channels.
            // No Minecraft options, config map, or instance map is read from the audio thread.
            entry.getValue().execute(channel -> channel.setVolume(gain));
        }
    }
}
