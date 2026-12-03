package ru.bloodhelper.client.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.BindManagerScreen;
import ru.bloodhelper.client.gui.BloodHelperScreen;

@Mixin(KeyboardHandler.class)
abstract class BindManagerKeyboardMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$captureBind(long window, int action, KeyEvent event, CallbackInfo ci) {
        var client = Minecraft.getInstance();
        if (BindManagerScreen.captureKeyboard(client, window, action, event)
                || BloodHelperScreen.captureKeyboard(client, window, action, event)) ci.cancel();
    }
}
