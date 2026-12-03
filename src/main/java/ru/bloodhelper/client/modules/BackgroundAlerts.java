package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDLProperties;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.BackgroundAlertsSettings;
import ru.bloodhelper.client.notifications.DesktopNotification;
import ru.bloodhelper.client.notifications.DesktopNotificationService;

/** Events are sampled on the client thread; only a native banner request runs in the worker. */
public final class BackgroundAlerts {
    private static final BackgroundAlertPolicy POLICY = new BackgroundAlertPolicy();
    private static DesktopNotificationService DESKTOP = new DesktopNotificationService();
    private static Object connection, configuration, disconnectingConnection;
    private static BackgroundAlertsSettings previousSettings;
    private static boolean enabled;
    private static long session, pendingDisconnectUntil, sdlWindow, nativeWindow;

    private BackgroundAlerts() {}

    public static void tick(Minecraft client) {
        if (client == null) return;
        prepare(client);
        BackgroundAlertsSettings settings = settings();
        if (!settings.enabled) return;
        if (pendingDisconnectUntil == 0 && client.player != null && client.level != null && client.getConnection() != null) {
            if (POLICY.combatStarted(CombatStateModule.active())) emit(client, BackgroundAlertPolicy.Event.COMBAT);
        }
        if (pendingDisconnectUntil != 0) {
            if (client.isWindowActive()) clearDisconnect();
            else if (client.gui.screen() instanceof DisconnectedScreen) {
                // Teardown/resource-pack cleanup can stall beyond the deadline before this first tick.
                clearDisconnect();
                emit(client, BackgroundAlertPolicy.Event.DISCONNECT);
            } else if (client.gui.screen() instanceof TitleScreen || client.gui.screen() instanceof JoinMultiplayerScreen
                    || now() > pendingDisconnectUntil) clearDisconnect();
        }
    }

    /** Pass the filtered accepted body for signed chat, or null for a server/system chat message. */
    public static void onMessage(Minecraft client, Component display, String body, boolean own) {
        if(ru.bloodhelper.client.hud.NotificationInbox.snoozed())return;
        if (client == null || own || pendingDisconnectUntil != 0 || !settings().enabled || !settings().mentions || client.isWindowActive()
                || client.player == null || client.level == null || client.getConnection() == null) return;
        prepare(client);
        String text = body != null ? body : display.getString(ChatMentionMatcher.MAX_TEXT + 1);
        if (text.isEmpty() || text.length() > ChatMentionMatcher.MAX_TEXT) return;
        String name = client.getUser().getName();
        int from = body == null ? ChatMentionMatcher.systemBodyStart(text) : 0;
        if (body == null && ChatMentionMatcher.systemIsOwnMessage(text, name, from)) return;
        if (!ChatMentionMatcher.find(text, name, from, text.length()).isEmpty())
            emit(client, BackgroundAlertPolicy.Event.MENTION);
    }

    /** The disconnect event precedes its screen; the next tick distinguishes a kick from Leave Game. */
    public static void onDisconnected(Minecraft client) {
        if (client == null) return;
        BackgroundAlertsSettings settings = settings();
        Object departing = connection == null ? client.getConnection() : connection;
        pendingDisconnectUntil = settings.enabled && settings.disconnect && departing != null
                && !client.isWindowActive() && !client.hasSingleplayerServer() ? now() + 30_000 : 0;
        disconnectingConnection = pendingDisconnectUntil == 0 ? null : departing;
        // Invalidate queued chat/combat alerts immediately, retaining only the pending disconnect.
        session++;
        DESKTOP.context(settings.enabled, client.isWindowActive(), session, nativeWindow);
        POLICY.reset();
        connection = null;
    }

    private static void prepare(Minecraft client) {
        BackgroundAlertsSettings settings = settings();
        boolean reset = configuration != BloodHelperClient.config() || previousSettings != settings
                || enabled != settings.enabled;
        Object next = client.getConnection();
        if (next != null && next != connection && next != disconnectingConnection) {
            connection = next;
            pendingDisconnectUntil = 0;
            reset = true;
        }
        if (reset) {
            configuration = BloodHelperClient.config(); previousSettings = settings; enabled = settings.enabled;
            POLICY.reset(); clearDisconnect(); session++;
        }
        if (settings.enabled && DESKTOP.supported() && sdlWindow != client.getWindow().handle()) {
            sdlWindow = client.getWindow().handle();
            try { nativeWindow = SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(sdlWindow), SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0); }
            catch (RuntimeException | LinkageError failure) { nativeWindow = 0; }
        }
        DESKTOP.context(settings.enabled, client.isWindowActive(), session, nativeWindow);
    }

    private static void clearDisconnect() { pendingDisconnectUntil = 0; disconnectingConnection = null; }

    private static void emit(Minecraft client, BackgroundAlertPolicy.Event event) {
        BackgroundAlertsSettings settings = settings();
        if (!POLICY.acquire(event, settings, client.isWindowActive(), now())) return;
        boolean ru = "ru".equals(BloodHelperClient.config().language);
        // Generic text is intentional even with Streamer Mode off: private chat, names and server
        // addresses never leave the game or remain visible in the Windows notification center.
        String body = switch (event) {
            case MENTION -> ru ? "Вас упомянули в чате" : "Someone mentioned you in chat";
            case COMBAT -> ru ? "Начался PvP. Вернитесь в игру" : "PvP started. Return to the game";
            case DISCONNECT -> ru ? "Соединение с сервером прервано" : "Disconnected from the server";
        };
        DESKTOP.submit(new DesktopNotification("BLOODHELPER", body, settings.sound));
    }

    /** Called after options/profile changes so a queued old-profile notification cannot escape. */
    public static void settingsChanged() {
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        session++;
        DESKTOP.context(settings().enabled, client.isWindowActive(), session, nativeWindow);
        prepare(client);
    }

    public static String status() { return DESKTOP.status(); }
    public static void close() { clearDisconnect(); DESKTOP.close(); }
    private static BackgroundAlertsSettings settings() { return BloodHelperClient.config().backgroundAlerts; }
    private static long now() { return System.nanoTime() / 1_000_000L; }
}
