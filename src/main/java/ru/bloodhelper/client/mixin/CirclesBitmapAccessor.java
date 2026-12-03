package ru.bloodhelper.client.mixin;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(targets="net.minecraft.client.gui.font.providers.BitmapProvider$Glyph")
public interface CirclesBitmapAccessor {
    @Accessor("imageData") net.minecraft.client.gui.font.providers.BitmapProvider.ImageDataHolder bloodhelper$data();
    @Accessor("offsetX") int bloodhelper$x();
    @Accessor("offsetY") int bloodhelper$y();
    @Accessor("width") int bloodhelper$width();
    @Accessor("height") int bloodhelper$height();
}
