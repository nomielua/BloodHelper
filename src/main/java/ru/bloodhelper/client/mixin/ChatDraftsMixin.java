package ru.bloodhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.ChatDraftState;
import ru.bloodhelper.client.modules.ChatDraftsModule;
import ru.bloodhelper.client.BloodHelperClient;

@Mixin(ChatScreen.class)
public abstract class ChatDraftsMixin {
    @Shadow protected EditBox input;
    @Shadow protected String initial;
    @Shadow protected boolean isDraft;
    @Unique private boolean bloodhelper$draftInitialized;
    @Unique private boolean bloodhelper$commandEntry;
    @Unique private Object bloodhelper$draftConnection;
    @Unique private Object bloodhelper$draftSettings;
    @Unique private boolean bloodhelper$sent;
    @Unique private ChatDraftState.Draft bloodhelper$resizeDraft;
    @Unique private ChatDraftState.Draft bloodhelper$closedDraft;

    @Inject(method = "init()V", at = @At("TAIL"))
    private void bloodhelper$restoreDraft(CallbackInfo callback) {
        if (bloodhelper$draftInitialized) {
            if (bloodhelper$closedDraft != null && ChatDraftsModule.active()
                    && bloodhelper$draftConnection == Minecraft.getInstance().getConnection()
                    && bloodhelper$draftSettings == BloodHelperClient.config().chatDrafts
                    && bloodhelper$closedDraft.text().equals(input.getValue())) {
                input.setCursorPosition(bloodhelper$closedDraft.cursor());
                input.setHighlightPos(bloodhelper$closedDraft.anchor());
            }
            bloodhelper$closedDraft = null;
            return;
        }
        bloodhelper$draftInitialized = true;
        bloodhelper$commandEntry = initial != null && initial.startsWith("/");
        bloodhelper$draftConnection = Minecraft.getInstance().getConnection();
        bloodhelper$draftSettings = BloodHelperClient.config().chatDrafts;
        ChatDraftState.Draft draft = ChatDraftsModule.restore(initial);
        if (draft != null) {
            input.setValue(draft.text());
            input.setCursorPosition(draft.cursor());
            input.setHighlightPos(draft.anchor());
            // Vanilla's special draft mode clears the entire message on Backspace.
            isDraft = false;
        }
    }

    @Inject(method = "resize", at = @At("HEAD"))
    private void bloodhelper$rememberSelection(int width, int height, CallbackInfo callback) {
        bloodhelper$resizeDraft = ChatDraftsModule.active() && input != null
                ? new ChatDraftState.Draft(input.getValue(), input.getCursorPosition(),
                ((ChatDraftEditBoxAccessor)input).bloodhelper$draftSelectionAnchor()) : null;
    }

    @Inject(method = "resize", at = @At("TAIL"))
    private void bloodhelper$restoreSelection(int width, int height, CallbackInfo callback) {
        if (bloodhelper$resizeDraft == null) return;
        input.setCursorPosition(bloodhelper$resizeDraft.cursor());
        input.setHighlightPos(bloodhelper$resizeDraft.anchor());
        bloodhelper$resizeDraft = null;
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void bloodhelper$saveDraft(CallbackInfo callback) {
        if (input == null || bloodhelper$draftSettings != BloodHelperClient.config().chatDrafts) return;
        bloodhelper$closedDraft = ChatDraftsModule.active() ? new ChatDraftState.Draft(input.getValue(),
                input.getCursorPosition(), ((ChatDraftEditBoxAccessor)input).bloodhelper$draftSelectionAnchor()) : null;
        ChatDraftsModule.closed(bloodhelper$draftConnection, input.getValue(), input.getCursorPosition(),
                ((ChatDraftEditBoxAccessor)input).bloodhelper$draftSelectionAnchor(), bloodhelper$sent, bloodhelper$commandEntry);
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"))
    private void bloodhelper$sentDraft(String message, boolean addToHistory, CallbackInfo callback) {
        bloodhelper$sent = true;
    }

    @Inject(method = "shouldDiscardDraft", at = @At("RETURN"), cancellable = true)
    private void bloodhelper$avoidDuplicateNativeDraft(CallbackInfoReturnable<Boolean> callback) {
        // This module owns its draft only while enabled. Minecraft's option stays unchanged.
        if (ChatDraftsModule.active()) callback.setReturnValue(true);
    }
}
