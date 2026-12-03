package ru.bloodhelper.client.mixin;

import java.io.IOException;
import java.io.InputStream;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.gui.BundledCjkFont;

/** Keep vanilla's FreeType provider and settings; only supply the original bytes differently. */
@Mixin(TrueTypeGlyphProviderDefinition.class)
public abstract class CompressedCjkFontMixin {
    @WrapOperation(method = "load", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/packs/resources/ResourceManager;open(Lnet/minecraft/resources/Identifier;)Ljava/io/InputStream;"))
    private InputStream bloodhelper$cjk(ResourceManager resources, Identifier id, Operation<InputStream> original) throws IOException {
        if ("bloodhelper".equals(id.getNamespace()) && "font/cjk.ttf".equals(id.getPath())
                && resources.getResource(id).isEmpty()) return BundledCjkFont.open();
        // A user resource pack providing its own cjk.ttf retains normal precedence.
        return original.call(resources, id);
    }
}
