package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(TitleScreen.class)
public abstract class CommunityTitleMixin extends net.minecraft.client.gui.screens.Screen {
    protected CommunityTitleMixin(net.minecraft.network.chat.Component title){super(title);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        return ru.bloodhelper.client.community.CommunityPanels.scroll(x,y,vertical,width,height)||super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void bloodhelper$community(GuiGraphicsExtractor g,int mx,int my,float delta,CallbackInfo ci){
        var window=net.minecraft.client.Minecraft.getInstance().getWindow();
        ru.bloodhelper.client.community.CommunityPanels.title(g,window.getGuiScaledWidth(),window.getGuiScaledHeight());
    }
}
