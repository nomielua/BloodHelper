package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.function.Supplier;
import ru.bloodhelper.client.config.WatermarkSettings;

/** Pure formatting keeps hidden fields out of the rendered text entirely. */
public final class WatermarkText {
    public enum Kind { BRAND, FPS, PING, SERVER, COORDINATES, CLOCK, SESSION, ONLINE }
    public record Part(Kind kind, String text) {}
    public record Coordinates(int x, int y, int z) {}
    public record Snapshot(int fps, int pingMs, String server, boolean singleplayer, int online,
                           String clock, long sessionSeconds, Coordinates coordinates) {
        public Snapshot(int fps, int pingMs, String server, boolean singleplayer, int online,
                        String clock, long sessionSeconds) {
            this(fps, pingMs, server, singleplayer, online, clock, sessionSeconds, null);
        }
    }
    private WatermarkText() {}
    public static String format(WatermarkSettings settings, Snapshot data, boolean hideServer, boolean russian) {
        return format(settings, data, hideServer, false, russian);
    }
    public static String format(WatermarkSettings settings, Snapshot data, boolean hideServer, boolean hideCoordinates, boolean russian) {
        return String.join(" | ", parts(settings, data, hideServer, hideCoordinates, russian).stream().map(Part::text).toList());
    }
    /** Hidden data is removed before layout, including its icon and occupied space. */
    public static List<Part> parts(WatermarkSettings settings, Snapshot data, boolean hideServer, boolean russian) {
        return parts(settings, data, hideServer, false, russian);
    }
    public static List<Part> parts(WatermarkSettings settings, Snapshot data, boolean hideServer, boolean hideCoordinates, boolean russian) {
        var parts = new ArrayList<Part>();
        String title = WatermarkSettings.cleanText(settings.text);
        if (!title.isEmpty()) parts.add(new Part(Kind.BRAND, title));
        if (settings.showFps) parts.add(new Part(Kind.FPS, number(data.fps()) + " FPS"));
        if (settings.showPing) parts.add(new Part(Kind.PING, number(data.pingMs()) + " Ping"));
        if (settings.showServer && !hideServer) {
            if (data.singleplayer()) parts.add(new Part(Kind.SERVER, russian ? "Одиночная игра" : "Singleplayer"));
            else if (data.server() != null && !data.server().isBlank())
                parts.add(new Part(Kind.SERVER, data.server()));
        }
        if (settings.showCoordinates && !hideCoordinates && data.coordinates() != null) {
            var point = data.coordinates();
            parts.add(new Part(Kind.COORDINATES, "X " + point.x() + " · Y " + point.y() + " · Z " + point.z()));
        }
        if (settings.showClock && data.clock() != null && !data.clock().isBlank()) parts.add(new Part(Kind.CLOCK, data.clock()));
        if (settings.showSession) parts.add(new Part(Kind.SESSION, (russian ? "Сессия " : "Session ") + duration(data.sessionSeconds())));
        if (settings.showOnline) parts.add(new Part(Kind.ONLINE, number(data.online()) + (russian ? " онлайн" : " online")));
        return List.copyOf(parts);
    }
    /** Privacy is checked before the supplier can access the live player position, including previews. */
    public static Coordinates coordinates(WatermarkSettings settings, boolean hideCoordinates, boolean preview,
                                          Supplier<Coordinates> livePosition) {
        if (!settings.showCoordinates || hideCoordinates) return null;
        return preview ? new Coordinates(123, 64, -456) : livePosition.get();
    }
    private static String number(int value) { return value < 0 ? "—" : Integer.toString(value); }
    static String duration(long seconds) {
        long safe = Math.max(0, seconds);
        return String.format(Locale.ROOT, "%02d:%02d:%02d", safe / 3600, safe / 60 % 60, safe % 60);
    }
}
