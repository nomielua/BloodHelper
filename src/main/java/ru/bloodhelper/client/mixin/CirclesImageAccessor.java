package ru.bloodhelper.client.mixin;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Minecraft 26.2+ owns the decoded image separately from individual bitmap glyphs. */
@Mixin(targets="net.minecraft.client.gui.font.providers.BitmapProvider$ImageDataHolder")
public interface CirclesImageAccessor {
    @Accessor("image") NativeImage bloodhelper$image();
}
