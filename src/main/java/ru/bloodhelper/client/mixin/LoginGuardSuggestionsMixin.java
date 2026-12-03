package ru.bloodhelper.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.LoginGuard;
@Mixin(CommandSuggestions.class)
public abstract class LoginGuardSuggestionsMixin {
 @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
 private void bloodhelper$hidePasswordSuggestions(GuiGraphicsExtractor g,int mouseX,int mouseY,CallbackInfo ci){
  if(!BloodHelperClient.config().loginGuard)return;
  var screen=Minecraft.getInstance().gui.screen();
  if(screen instanceof ChatScreen&&LoginGuard.secretStart(((LoginGuardChatAccessor)screen).bloodhelper$loginInput().getValue())>=0)ci.cancel();
 }
}
