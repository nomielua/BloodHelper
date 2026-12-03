package ru.bloodhelper.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.LoginGuard;
@Mixin(EditBox.class)
public abstract class LoginGuardInputMixin {
 @Inject(method="extractWidgetRenderState",at=@At("HEAD"),cancellable=true)
 private void bloodhelper$hidePassword(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta,CallbackInfo ci){
  if(!BloodHelperClient.config().loginGuard)return;
  var screen=Minecraft.getInstance().gui.screen();
  if(!(screen instanceof ChatScreen)||((LoginGuardChatAccessor)screen).bloodhelper$loginInput()!=(Object)this)return;
  EditBox input=(EditBox)(Object)this;int start=LoginGuard.secretStart(input.getValue());if(start<0)return;
  int x=input.getX()+(input.isBordered()?4:0),y=input.getY()+(input.isBordered()?(input.getHeight()-8)/2:0);
  String prefix=input.getValue().substring(0,start);
  var font=Minecraft.getInstance().font;
  if(input.isBordered())UiDraw.border(g,input.getX(),input.getY(),input.getWidth(),input.getHeight(),3,0xFF141419,0xFF686875);
  g.text(font,prefix,x,y,0xFFE0E0E0,true);
  int left=Math.min(x+font.width(prefix)+2,input.getX()+input.getWidth()-4);
  int width=Math.max(0,input.getX()+input.getWidth()-4-left);
  // The strip has a constant width, revealing neither letters nor password length.
  UiDraw.roundedSolid(g,left,y-1,width,11,3,0xFF4B4F59);
  UiDraw.roundedSolid(g,left+2,y+1,Math.max(0,width-4),7,2,0xFF777C86);
  UiDraw.roundedSolid(g,left+4,y+3,Math.max(0,width-8),3,1,0xFF999DA5);
  ci.cancel();
 }
}
