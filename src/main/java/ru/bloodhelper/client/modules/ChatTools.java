package ru.bloodhelper.client.modules;

import java.time.Instant;


import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.compat.ExternalChatPatches;

/** A local history of messages actually accepted for display, after Fabric chat callbacks. */
public final class ChatTools {
    private static final ChatHistory<Component> HISTORY = new ChatHistory<>(500);
    private static final ArrayDeque<WeakReference<MutableComponent>> TIMESTAMPS = new ArrayDeque<>();
    private static int timestampColor = -1;
    private static Object connection;
    private static UUID account;
    private ChatTools() {}

    private static long nicknameGeneration;
    private static boolean nicknameMode, quickMode, staffActive, headsMode, chatHeadsMode;
    private static Object nicknameConnection;
    public static long nicknameGeneration() {
        var cfg = BloodHelperClient.config();
        boolean copy = cfg.nicknameCopy, quick = cfg.sanctions.enabled && cfg.sanctions.quickSanction;
        boolean active = ru.bloodhelper.client.access.StaffAccess.active();
        Object connection = Minecraft.getInstance().getConnection();
        if (cfg.heads.enabled != headsMode || cfg.heads.chat != chatHeadsMode || copy != nicknameMode || quick != quickMode || active != staffActive || connection != nicknameConnection) {
            headsMode = cfg.heads.enabled; chatHeadsMode = cfg.heads.chat; nicknameMode = copy; quickMode = quick; staffActive = active; nicknameConnection = connection; nicknameGeneration++;
        }
        return nicknameGeneration;
    }
    public static void tick(Minecraft client) { ensureSession(client); refreshTimestampColors(); nicknameGeneration(); }

    /** Recolours only prefixes created by this module; signed/original message bodies stay untouched. */
    public static void refreshTimestampColors() {
        int color = ThemeColors.timestamp();
        if (color == timestampColor) return;
        timestampColor = color;
        boolean changed = false;
        for (var iterator = TIMESTAMPS.iterator(); iterator.hasNext();) {
            MutableComponent prefix = iterator.next().get();
            if (prefix == null) iterator.remove();
            else { prefix.withColor(color); changed = true; }
        }
        if (changed) Minecraft.getInstance().gui.hud.getChat().rescaleChat();
    }

    private static boolean ensureSession(Minecraft client) {
        var next = client.getConnection();
        UUID nextAccount = next == null ? null : next.getLocalGameProfile().id();
        if (next != connection || !Objects.equals(nextAccount, account)) {
            if (!ExternalChatPatches.loaded() || account != null && nextAccount != null && !Objects.equals(nextAccount, account)) HISTORY.clear();
            connection = next;
            if (nextAccount != null || !ExternalChatPatches.loaded()) account = nextAccount;
        }
        HISTORY.setCapacity(BloodHelperClient.config().chatTools.maxMessages);
        return connection != null;
    }

    /** A copied display wrapper preserves the original component, styles, signature and trust tag. */
    public static Component receiveForDisplay(Component original, MessageSignature signature, Object tag) {
        ChatTimestamps.Saved saved = ChatTimestamps.read(original);
        boolean external = ExternalChatPatches.loaded() || saved != null && saved.chatPatches();
        boolean restored = ExternalChatPatches.restoring(tag);
        Component body = saved == null ? original : saved.body();
        java.util.function.UnaryOperator<Component> decorate = part -> HeadsModule.decorate(CoordinateLinksModule.receiveForDisplay(
                restored ? ru.bloodhelper.client.access.StaffAccess.decorateNicknames(part) : ru.bloodhelper.client.access.StaffAccess.display(ChatMentionsModule.receiveForDisplay(part, signature), signature)), part);
        Component display = saved == null ? decorate.apply(body) : saved.mapBody(decorate);
        boolean connected = ensureSession(Minecraft.getInstance());
        if ((!connected && !external) || !BloodHelperClient.config().chatTools.enabled) return display;
        Instant received = ChatTimestamps.receivedAt(saved, external, restored, Instant::now);
        HISTORY.add(body.copy(), ChatFormatting.stripFormatting(body.getString()), signature, received);
        Component withClock = ChatTimestamps.showSavedClock(display, saved, BloodHelperClient.config().chatTools.timestamps, ThemeColors.timestamp());
        if (withClock != display && withClock.getSiblings().getFirst() instanceof MutableComponent clock) {
            TIMESTAMPS.addLast(new WeakReference<>(clock));
            while (TIMESTAMPS.size() > 4096) TIMESTAMPS.removeFirst();
        }
        display = withClock;
        // Preserve Chat Patches' wrapper, saved log and repeat counter.
        if (saved != null || external || received == null || !BloodHelperClient.config().chatTools.timestamps) return display;
        MutableComponent prefix = ChatTimestamps.prefix(received, ThemeColors.timestamp());
        TIMESTAMPS.addLast(new WeakReference<>(prefix));
        while (TIMESTAMPS.size() > 4096) TIMESTAMPS.removeFirst();
        return Component.empty().append(prefix).append(display.copy());
    }

    /** Preserve timestamp/repeat metadata when relinking old Chat Patches messages. */
    public static Component nicknameLinks(Component original) {
        ChatTimestamps.Saved saved = ChatTimestamps.read(original);
        return saved == null ? nicknameBody(original) : saved.mapBody(ChatTools::nicknameBody);
    }
    private static Component nicknameBody(Component original) {
        Component body = HeadsModule.withoutOwnHead(original);
        return HeadsModule.decorate(ru.bloodhelper.client.access.StaffAccess.decorateNicknames(body), original);
    }
    public static String time(Instant instant) { return ChatTimestamps.time(instant); }
    public static List<ChatHistory.Row<Component>> rows(String query) {
        ensureSession(Minecraft.getInstance());
        return HISTORY.rows(query, ExternalChatPatches.loaded() ? ExternalChatPatches.option("counter", BloodHelperClient.config().chatTools.groupDuplicates) : BloodHelperClient.config().chatTools.groupDuplicates);
    }
    public static int size() { return HISTORY.size(); }
    public static void delete(MessageSignature signature) { HISTORY.delete(signature); }
    public static void clear() { HISTORY.clear(); }
    public static void openScreen(Screen parent) { Minecraft.getInstance().gui.setScreen(new ChatHistoryScreen(parent)); }
}
