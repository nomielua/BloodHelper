package ru.bloodhelper.client.mixin;
// Adapted from Bloodstone Circles 2.0.1, MIT. Cache follows the actually loaded font providers.
import com.mojang.blaze3d.font.GlyphProvider;
import java.util.List;
import it.unimi.dsi.fastutil.ints.*;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.circles.*;
@Mixin(FontSet.class)
public abstract class CirclesFontSetMixin implements GlyphColorSource {
    @Shadow private List<GlyphProvider> activeProviders;
    @Unique private final Int2IntMap bloodhelper$colors=new Int2IntOpenHashMap();
    public int bloodstonecircles$getColor(int point){
        if(bloodhelper$colors.containsKey(point))return bloodhelper$colors.get(point);
        int color=DominantColor.UNKNOWN;
        for(var provider:activeProviders){
            var glyph=provider.getGlyph(point);if(glyph==null)continue;
            if(glyph instanceof CirclesBitmapAccessor bitmap){
                var image=((CirclesImageAccessor)(Object)bitmap.bloodhelper$data()).bloodhelper$image();int x=bitmap.bloodhelper$x(),y=bitmap.bloodhelper$y();
                color=DominantColor.extract(bitmap.bloodhelper$width(),bitmap.bloodhelper$height(),(a,b)->image.getPixel(x+a,y+b));
            }break;
        }
        if(bloodhelper$colors.size()>=4096)bloodhelper$colors.clear();
        bloodhelper$colors.put(point,color);return color;
    }
    @Inject(method="resetTextures",at=@At("HEAD"))
    private void bloodhelper$reload(CallbackInfo ci){bloodhelper$colors.clear();}
}
