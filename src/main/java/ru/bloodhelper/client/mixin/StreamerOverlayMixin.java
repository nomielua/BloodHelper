package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.modules.StreamerMode;

@Mixin(Gui.class)
public abstract class StreamerOverlayMixin {
    @Inject(method = {"renderScoreboardSidebar", "renderTabList", "renderTitle", "renderOverlayMessage", "renderBossOverlay"},
            at = @At("HEAD"), cancellable = true)
    private void bloodhelper$hideServerOverlays(CallbackInfo callback) {
        if (StreamerMode.hideServerOverlays()) callback.cancel();
    }
}
