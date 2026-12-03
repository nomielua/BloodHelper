package ru.bloodhelper.client.mixin;
import net.minecraft.client.gui.font.*;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(FontManager.class)
public interface CirclesFontManagerAccessor {
    @Invoker("getFontSetRaw") FontSet bloodhelper$font(Identifier id);
}
