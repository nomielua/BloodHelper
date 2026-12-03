package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.ReGlassGui;
@Mixin(Screen.class)
public abstract class ReGlassScreenMixin {
    @Inject(method="extractRenderStateWithTooltipAndSubtitles",at=@At("HEAD"))
    private void bloodhelper$containerFrame(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta,CallbackInfo ci) { ReGlassGui.beginContainer(); }

    @Inject(method="extractMenuBackgroundTexture",at=@At("HEAD"),cancellable=true)
    private static void bloodhelper$background(GuiGraphicsExtractor g,Identifier id,int x,int y,float u,float v,int w,int h,CallbackInfo ci) {
        if(ReGlassGui.active() && ru.bloodhelper.client.gui.ReGlassResources.vanillaTexture(id)
                && !ru.bloodhelper.client.gui.ReGlassResources.customContainer()
                && ReGlassGui.panel(g,x,y,w,h,0,0xC0202734)) ci.cancel();
    }
}
