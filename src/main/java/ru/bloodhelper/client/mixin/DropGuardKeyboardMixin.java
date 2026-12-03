package ru.bloodhelper.client.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.DropGuardModule;

@Mixin(KeyboardHandler.class)
abstract class DropGuardKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void bloodhelper$dropPhysicalKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        DropGuardModule.keyInput(Minecraft.getInstance(), window, action, event);
    }
}
