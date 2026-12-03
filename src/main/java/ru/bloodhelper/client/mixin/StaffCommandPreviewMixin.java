package ru.bloodhelper.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.access.StaffAccess;

/** Only the authenticated private runtime may ask to preview a matching command. */
@Mixin(ClientPacketListener.class)
public abstract class StaffCommandPreviewMixin {
    @Inject(method="sendCommand", at=@At("HEAD"), cancellable=true)
    private void bloodhelper$reviewCommand(String command, CallbackInfo callback) {
        if (StaffAccess.interceptChat("/" + command)) callback.cancel();
    }
    /** Both vanilla send branches return after queuing a packet; cancelled HEAD paths do not reach these returns. */
    @Inject(method="sendCommand", at=@At("RETURN"))
    private void bloodhelper$sentCommand(String command, CallbackInfo callback) {
        StaffAccess.commandSent("/" + command);
    }
    @Inject(method="sendUnsignedCommand", at=@At("RETURN"), require=0)
    private void bloodhelper$sentUnsigned(String command, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue()) StaffAccess.commandSent("/" + command);
    }
}
