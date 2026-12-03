package ru.bloodhelper.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.InventorySearch;
@Mixin(KeyboardHandler.class)
public abstract class InventorySearchKeyboardMixin {
    @Inject(method="charTyped", at=@At("HEAD"), cancellable=true)
    private void bloodhelper$searchCharacter(long window, CharacterEvent event, CallbackInfo ci) {
        if(window==Minecraft.getInstance().getWindow().handle() && (ru.bloodhelper.client.modules.InventoryProfiles.character(event) || InventorySearch.character(event)))ci.cancel();
    }
}
