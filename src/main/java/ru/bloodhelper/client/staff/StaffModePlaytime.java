package ru.bloodhelper.client.staff;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Local, private playtime counters for staff review. No chat or server data is sent. */
public final class StaffModePlaytime {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Long> TOTALS = new LinkedHashMap<>();
    private static Path file;
    private static String mode;
    private static long last, lastSave;
    private StaffModePlaytime() {}
    public static void initialize(Path configDir) {
        file = configDir.resolve("bloodhelper-staff-playtime.json");
        try {
            if (Files.isRegularFile(file)) {
                Map<?, ?> loaded = JSON.fromJson(Files.readString(file), new TypeToken<Map<String, Long>>(){}.getType());
                if (loaded != null) loaded.forEach((k,v) -> { if (k instanceof String key && v instanceof Number n && n.longValue() >= 0) TOTALS.put(key, n.longValue()); });
            }
        } catch (Exception ignored) {}
    }
    public static void tick(Minecraft mc) {
        if (file == null) return;
        long now = System.currentTimeMillis();
        if (mode == null) mode = detect(mc);
        if (last != 0 && mode != null && mc.level != null) TOTALS.merge(mode, Math.min(5_000L, now - last), Long::sum);
        last = now;
        if (now - lastSave >= 5_000L) { save(); lastSave = now; }
    }
    public static void disconnected() { save(); mode = null; last = 0; lastSave = 0; }
    public static Map<String, Long> snapshot() { return Map.copyOf(TOTALS); }
    private static String detect(Minecraft mc) {
        if (mc.level == null) return null;
        String server = mc.getCurrentServer() == null ? "singleplayer" : mc.getCurrentServer().ip;
        String dimension = mc.level.dimension().identifier().toString();
        return server + " • " + dimension;
    }
    private static void save() {
        if (file == null) return;
        try { Files.createDirectories(file.getParent()); Files.writeString(file, JSON.toJson(TOTALS)); } catch (IOException ignored) {}
    }
}
