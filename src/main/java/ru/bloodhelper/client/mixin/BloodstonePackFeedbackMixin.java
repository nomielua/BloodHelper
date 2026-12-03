package ru.bloodhelper.client.mixin;

import java.util.UUID;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.bloodhelper.client.resourcepack.BloodstoneResourcePack;

/** Observe real completion; the vanilla delegate alone sends all protocol responses. */
@Mixin(DownloadedPackSource.class)
public abstract class BloodstonePackFeedbackMixin {
    @Shadow PackLoadFeedback packFeedback;

    @Inject(method = "configureForServerControl", at = @At("TAIL"))
    private void bloodhelper$observe(Connection connection, ServerPackManager.PackPromptStatus prompt, CallbackInfo ci) {
        PackLoadFeedback vanilla = packFeedback;
        packFeedback = new PackLoadFeedback() {
            @Override public void reportUpdate(UUID id, Update update) { vanilla.reportUpdate(id, update); }
            @Override public void reportFinalResult(UUID id, FinalResult result) {
                vanilla.reportFinalResult(id, result);
                BloodstoneResourcePack.feedback(connection, id, result);
            }
        };
    }

    @Inject(method = "cleanupAfterDisconnect", at = @At("HEAD"))
    private void bloodhelper$disconnected(CallbackInfo ci) { BloodstoneResourcePack.disconnected(); }
}
