package ru.bloodhelper.client.modules;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ChatMentionsSettings;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.hud.FeatureAlerts;

/** Accepted incoming messages only: detection never edits signed message bodies or the wire protocol. */
public final class ChatMentionsModule {
    public static final String OWNER = "chatMentions";
    private static final ArrayDeque<Incoming> PENDING = new ArrayDeque<>();
    private static final ChatMentionAlertGate ALERT_GATE = new ChatMentionAlertGate();
    private static Object connection;
    private static ru.bloodhelper.client.config.ClientConfig configuration;
    private static ChatMentionsSettings configurationSettings;
    private static UUID account;
    private static boolean registered;
    private record Incoming(Component component, String display, MessageSignature signature,
                            String body, boolean own, long receivedAt) {}
    private ChatMentionsModule() {}

    public static void register() {
        if (registered) return;
        registered = true;
        ClientReceiveMessageEvents.CHAT.register((display, signed, sender, params, received) -> {
            Minecraft client = Minecraft.getInstance();
            if (!active(client) && !backgroundMessages(client)) return;
            UUID local = client.getConnection().getLocalGameProfile().id();
            boolean own = signed != null && local.equals(signed.sender())
                    || sender != null && local.equals(sender.id());
            if (signed == null && sender == null)
                own = client.getUser().getName().equalsIgnoreCase(params.name().getString(64));
            Component body = signed == null ? null : signed.filterMask().isEmpty()
                    ? signed.decoratedContent() : signed.filterMask().applyWithFormatting(signed.signedContent());
            String bodyText = body == null ? null : boundedText(body);
            BackgroundAlerts.onMessage(client, display, bodyText, own);
            if (active(client)) observe(client, display, signed == null ? null : signed.signature(), bodyText, own);
        });
        ClientReceiveMessageEvents.GAME.register((display, overlay) -> {
            Minecraft client = Minecraft.getInstance();
            if (!overlay && (active(client) || backgroundMessages(client))) {
                BackgroundAlerts.onMessage(client, display, null, false);
                if (active(client)) observe(client, display, null, null, false);
            }
        });
    }

    private static void observe(Minecraft client, Component display, MessageSignature signature, String body, boolean own) {
        ensureSession(client);
        String text = boundedText(display);
        if (text == null) return;
        PENDING.addLast(new Incoming(display, text, signature, body, own, now()));
        while (PENDING.size() > 32) PENDING.removeFirst();
    }

    /** Called only at the existing vanilla GuiMessage construction point, after accepted-message callbacks. */
    public static Component receiveForDisplay(Component original, MessageSignature signature) {
        Minecraft client = Minecraft.getInstance();
        if (!active(client)) return original;
        ensureSession(client);
        String text = boundedText(original);
        if (text == null) return original;
        Incoming incoming = take(original, text, signature);
        if (incoming == null || incoming.own) return original;
        String name = client.getUser().getName();
        int from = 0, to = text.length();
        if (incoming.body != null) {
            if (incoming.body.isEmpty()) return original;
            from = text.lastIndexOf(incoming.body);
            if (from < 0) return original; // A different mod replaced or hid the actual body.
            to = from + incoming.body.length();
        } else {
            from = ChatMentionMatcher.systemBodyStart(text);
            if (ChatMentionMatcher.systemIsOwnMessage(text, name, from)) return original;
        }
        var matches = ChatMentionMatcher.find(text, name, from, to);
        if (matches.isEmpty()) return original;
        ChatMentionsSettings settings = settings();
        if ((settings.notification || settings.sound) && ALERT_GATE.acquire(now(), settings.cooldownSeconds)) {
            if (settings.notification) {
                boolean ru = "ru".equals(BloodHelperClient.config().language);
                FeatureAlerts.push(OWNER, "mention", ru ? "Упоминание" : "Chat mention",
                        ru ? "Вас упомянули в чате" : "Someone mentioned you in chat", "chat");
            }
            if (settings.sound && settings.soundVolume > 0)
                ru.bloodhelper.client.hud.NotificationSounds.play(client, ru.bloodhelper.client.config.NotificationSoundSettings.Event.CHAT_MENTION, 1.3f, (float)Math.clamp(settings.soundVolume, 0, .5));
        }
        return settings.highlight ? ChatMentionHighlight.apply(original, matches, ThemeColors.timestamp()) : original;
    }

    private static Incoming take(Component component, String display, MessageSignature signature) {
        long now = now();
        for (var iterator = PENDING.iterator(); iterator.hasNext();) {
            Incoming item = iterator.next();
            if (now - item.receivedAt > 1000) { iterator.remove(); continue; }
            if (item.component == component || Objects.equals(item.signature, signature) && item.display.equals(display)) {
                iterator.remove();
                return item;
            }
        }
        return null;
    }

    public static void tick(Minecraft client) {
        if (!active(client)) {
            if (connection != null || !PENDING.isEmpty()) reset();
            return;
        }
        ensureSession(client);
        long cutoff = now() - 1000;
        while (!PENDING.isEmpty() && PENDING.getFirst().receivedAt < cutoff) PENDING.removeFirst();
    }

    private static boolean backgroundMessages(Minecraft client) {
        var settings = BloodHelperClient.config().backgroundAlerts;
        return settings.enabled && settings.mentions && !client.isWindowActive()
                && client.player != null && client.level != null && client.getConnection() != null;
    }
    private static boolean active(Minecraft client) {
        return settings().enabled && !StreamerMode.hideChat()
                && client.player != null && client.level != null && client.getConnection() != null;
    }
    private static void ensureSession(Minecraft client) {
        var next = client.getConnection();
        UUID nextAccount = next == null ? null : next.getLocalGameProfile().id();
        if (connection != next || !Objects.equals(account, nextAccount) || configuration != BloodHelperClient.config() || configurationSettings != settings()) {
            reset();
            connection = next;
            configuration = BloodHelperClient.config();
            configurationSettings = settings();
            account = nextAccount;
        }
    }
    public static void reset() {
        connection = null;
        configuration = null;
        configurationSettings = null;
        account = null;
        PENDING.clear();
        ALERT_GATE.clear();
        FeatureAlerts.clearOwner(OWNER);
    }
    private static ChatMentionsSettings settings() { return BloodHelperClient.config().chatMentions; }
    private static long now() { return System.nanoTime() / 1_000_000L; }
    private static String boundedText(Component component) {
        String text = component.getString(ChatMentionMatcher.MAX_TEXT + 1);
        return text.length() > ChatMentionMatcher.MAX_TEXT ? null : text;
    }
}
