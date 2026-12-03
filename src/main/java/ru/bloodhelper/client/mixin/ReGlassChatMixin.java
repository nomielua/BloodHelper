package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import ru.bloodhelper.client.gui.ReGlassChatContext;

@Mixin(ChatComponent.class)
public abstract class ReGlassChatMixin {
    @WrapMethod(method = "render")
    private void bloodhelper$chat(GuiGraphics graphics, Font font, int tick, int mouseX, int mouseY,
            boolean focused, boolean hide, Operation<Void> original) {
        ReGlassChatContext.enter();
        try { original.call(graphics, font, tick, mouseX, mouseY, focused, hide); }
        finally { ReGlassChatContext.exit(); }
    }
}
