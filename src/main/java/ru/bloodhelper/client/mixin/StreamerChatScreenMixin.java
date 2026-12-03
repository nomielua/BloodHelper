package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.StreamerMode;

import static ru.bloodhelper.client.hud.HudStyle.tr;

@Mixin(ChatScreen.class)
public abstract class StreamerChatScreenMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$hideInputAndSuggestions(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta,
                                                     CallbackInfo callback) {
        if (!StreamerMode.hideChat()) return;
        String label = tr("Streamer Mode · Чат и ввод скрыты", "Streamer Mode · Chat and input hidden");
        var font = CustomFont.regular();
        String visible = font.ellipsize(label, 10, Math.max(1, g.guiWidth() - 22));
        UiDraw.rounded(g, 4, g.guiHeight() - 22, g.guiWidth() - 8, 18, 5, 0xDA18181C);
        font.draw(g, visible, 10, g.guiHeight() - 18, 10, 0xFFE4E4E8);
        // Only pixels are suppressed: native typing, commands and chat history remain intact.
        callback.cancel();
    }
}
