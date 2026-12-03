package ru.bloodhelper.client.modules;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.WaypointSettings;
import ru.bloodhelper.client.gui.ThemeColors;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Only locally issued event objects are actionable. No command or server custom-event packet is sent. */
public final class CoordinateLinksModule {
    public static final Identifier EVENT = Identifier.fromNamespaceAndPath("bloodhelper", "coordinate_link");
    private record Link(Object connection, WaypointSettings.Entry entry) {}
    private static final IdentityHashMap<ClickEvent, Link> LINKS = new IdentityHashMap<>();
    private static final ArrayDeque<ClickEvent> ORDER = new ArrayDeque<>();
    private static Object connection, settings;
    private CoordinateLinksModule() {}

    public static void tick(Minecraft client) {
        Object next = client.getConnection(), nextSettings = BloodHelperClient.config().coordinateLinks;
        if (!BloodHelperClient.config().coordinateLinks.enabled || next == null
                || next != connection || nextSettings != settings) {
            reset(); connection = next; settings = nextSettings;
        }
    }

    public static Component receiveForDisplay(Component original) {
        Minecraft client = Minecraft.getInstance();
        tick(client);
        if (!active(client)) return original;
        var matches = CoordinateParser.find(original.getString(CoordinateParser.MAX_TEXT + 1));
        return CoordinateLinkDisplay.apply(original, matches, coordinates -> {
            var entry = new WaypointSettings.Entry();
            entry.scope = WaypointsModule.currentScope(); entry.dimension = WaypointsModule.currentDimension();
            entry.name = tr("Метка из чата", "Chat waypoint");
            entry.x = coordinates.x(); entry.y = coordinates.y() == null ? client.player.blockPosition().getY() : coordinates.y();
            entry.z = coordinates.z(); entry.color = ThemeColors.accent() | 0xFF000000;
            ClickEvent event = new ClickEvent.Custom(EVENT, Optional.empty());
            LINKS.put(event, new Link(client.getConnection(), entry)); ORDER.addLast(event);
            while (ORDER.size() > 512) LINKS.remove(ORDER.removeFirst());
            return event;
        }, Component.literal(tr("Создать метку", "Create waypoint")), ThemeColors.timestamp());
    }

    /** Return true also for forged/expired reserved events so they never reach the network fallback. */
    public static boolean clicked(Style style, boolean insertion, Screen parent) {
        if (style == null || !(style.getClickEvent() instanceof ClickEvent.Custom custom)
                || !EVENT.equals(custom.id())) return false;
        if (insertion) return style.getInsertion() == null;
        Minecraft client = Minecraft.getInstance(); tick(client);
        Link link = LINKS.get(custom);
        if (active(client) && link != null && link.connection == client.getConnection())
            client.gui.setScreen(new CoordinateLinkScreen(parent, link.entry, link.connection));
        return true;
    }

    private static boolean active(Minecraft client) {
        return BloodHelperClient.config().coordinateLinks.enabled && !StreamerMode.hideChat()
                && !StreamerMode.hideCoordinates() && client.player != null && client.level != null
                && client.getConnection() != null;
    }
    public static void settingsChanged() { tick(Minecraft.getInstance()); }
    public static void reset() { LINKS.clear(); ORDER.clear(); connection = null; settings = null; }
}
