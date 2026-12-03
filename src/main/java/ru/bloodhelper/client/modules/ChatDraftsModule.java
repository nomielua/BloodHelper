package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;

public final class ChatDraftsModule {
    private static final ChatDraftState STATE = new ChatDraftState();
    private ChatDraftsModule() {}

    public static boolean active() {
        var client = Minecraft.getInstance();
        return BloodHelperClient.config().chatDrafts.enabled && client.getConnection() != null
                && client.player != null && client.level != null;
    }
    public static void tick(Minecraft client) {
        STATE.update(client.getConnection(), BloodHelperClient.config().chatDrafts, active());
    }
    public static ChatDraftState.Draft restore(String initial) {
        tick(Minecraft.getInstance());
        return STATE.restore(initial);
    }
    public static void closed(Object owner, String text, int cursor, int anchor, boolean sent, boolean commandEntry) {
        tick(Minecraft.getInstance());
        STATE.closed(owner, text, cursor, anchor, sent, commandEntry);
    }
    public static void settingsChanged() { tick(Minecraft.getInstance()); }
    public static void reset() { STATE.clear(); }
}
