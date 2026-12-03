package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.StreamerMode;

import static ru.bloodhelper.client.hud.HudStyle.tr;

@Mixin(EditBox.class)
public abstract class StreamerAddressInputMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$maskAddress(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (!StreamerMode.hideServerAddress()) return;
        var screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof DirectJoinServerScreen) && !(screen instanceof ManageServerScreen)) return;
        EditBox input = (EditBox)(Object)this;
        UiDraw.border(g, input.getX(), input.getY(), input.getWidth(), input.getHeight(), 3,
                0xFF141419, input.isFocused() ? 0xFF888894 : 0xFF43434B);
        CustomFont.regular().draw(g, tr("Скрыто · Streamer Mode", "Hidden · Streamer Mode"),
                input.getX() + 6, input.getY() + (input.getHeight() - 10) / 2f, 10, 0xFFB7B7C1);
        // getValue(), cursor and network code always keep the original address.
        callback.cancel();
    }
}
