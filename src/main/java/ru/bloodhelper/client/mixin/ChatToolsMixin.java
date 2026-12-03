package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.bloodhelper.client.modules.ChatTools;
import ru.bloodhelper.client.modules.ChatMessageGroups;
import ru.bloodhelper.client.BloodHelperClient;

@Mixin(ChatComponent.class)
public abstract class ChatToolsMixin implements ru.bloodhelper.client.modules.ChatNicknameRefresh {
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow protected abstract void refreshTrimmedMessages();
    @Unique private final ChatMessageGroups bloodhelper$groups = new ChatMessageGroups(2000);
    @Unique private Component bloodhelper$original;
    @Unique private Component bloodhelper$prepared;
    @Unique private Object bloodhelper$connection;

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("HEAD"))
    private void bloodhelper$captureOriginal(Component content, MessageSignature signature, net.minecraft.client.multiplayer.chat.GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        bloodhelper$original = content;
        bloodhelper$prepared = null;
        Object connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != bloodhelper$connection) {
            bloodhelper$groups.clear(); bloodhelper$connection = connection;
        }
    }

    @ModifyArgs(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;<init>(ILnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V"))
    private void bloodhelper$displayMessage(Args arguments) {
        Component display = ChatTools.receiveForDisplay(arguments.get(1), arguments.get(2), arguments.get(4));
        var settings = BloodHelperClient.config().chatTools;
        if (ru.bloodhelper.client.compat.ExternalChatPatches.loaded() || !settings.enabled || !settings.groupDuplicates || bloodhelper$connection == null) {
            bloodhelper$groups.clear(); arguments.set(1, display); return;
        }
        var incoming = new GuiMessage(arguments.get(0), display, arguments.get(2), arguments.get(3), arguments.get(4));
        var result = bloodhelper$groups.accept(bloodhelper$original, incoming,
                allMessages.isEmpty() ? null : allMessages.getFirst(), true);
        if (result.replacesPrevious()) {
            allMessages.removeFirst();
            // The last wrapped line is at index 0; the next endOfEntry starts the older message.
            int removed = 0;
            if (!trimmedMessages.isEmpty()) {
                trimmedMessages.removeFirst(); removed++;
                while (!trimmedMessages.isEmpty() && !trimmedMessages.getFirst().endOfEntry()) {
                    trimmedMessages.removeFirst(); removed++;
                }
            }
            chatScrollbarPos = Math.max(0, chatScrollbarPos - removed);
        }
        arguments.set(1, result.message().content());
        bloodhelper$prepared = result.message().content();
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("TAIL"))
    private void bloodhelper$bindStoredMessage(Component content, MessageSignature signature, net.minecraft.client.multiplayer.chat.GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        if (bloodhelper$prepared != null && !allMessages.isEmpty())
            bloodhelper$groups.rebind(bloodhelper$prepared, allMessages.getFirst());
        bloodhelper$prepared = null;
    }

    @Inject(method = "deleteMessage", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$deleteMessage(MessageSignature signature, CallbackInfo callback) {
        ChatTools.delete(signature);
        if (bloodhelper$groups.delete(signature, allMessages)) {
            refreshTrimmedMessages(); callback.cancel();
        }
    }

    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void bloodhelper$clearMessages(boolean clearSentHistory, CallbackInfo callback) {
        if (!clearSentHistory || !ru.bloodhelper.client.compat.ExternalChatPatches.loaded()
                || ru.bloodhelper.client.compat.ExternalChatPatches.option("vanillaClearing", false)) ChatTools.clear();
        bloodhelper$groups.clear();
    }

    @Unique private long bloodhelper$nicknameGeneration = -1;
    @Override public void bloodhelper$refreshNicknameLinks() {
        long generation = ChatTools.nicknameGeneration();
        if (generation == bloodhelper$nicknameGeneration) return;
        bloodhelper$nicknameGeneration = generation;
        boolean changed = false;
        for (int i = 0; i < allMessages.size(); i++) {
            GuiMessage old = allMessages.get(i);
            Component next = ChatTools.nicknameLinks(old.content());
            if (next == old.content()) continue;
            GuiMessage replacement = new GuiMessage(old.addedTime(), next, old.signature(), old.source(), old.tag());
            allMessages.set(i, replacement); bloodhelper$groups.rebind(old.content(), replacement); changed = true;
        }
        if (changed) refreshTrimmedMessages();
    }
}
