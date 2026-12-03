package ru.bloodhelper.client.circles;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import ru.bloodhelper.client.mixin.*;
public final class LoadedGlyphColors {
    private LoadedGlyphColors() {}
    public static int resolve(Style style,int point){
        if(!(style.getFont() instanceof FontDescription.Resource font))return DominantColor.UNKNOWN;
        var manager=((CirclesMinecraftAccessor)Minecraft.getInstance()).bloodhelper$fontManager();
        var storage=((CirclesFontManagerAccessor)manager).bloodhelper$font(font.id());
        int rgb=((GlyphColorSource)storage).bloodstonecircles$getColor(point);
        return rgb==DominantColor.UNKNOWN||style.getColor()==null?rgb:DominantColor.tint(rgb,style.getColor().getValue());
    }
}
