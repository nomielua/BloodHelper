package ru.bloodhelper.client.inventory;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** Local item templates, separate from shareable client settings. Disk work never runs in a frame. */
public final class InventoryLayoutStore {
    public static final int LIMIT = 32;
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        var thread = new Thread(r, "BloodHelper inventory profiles");
        thread.setDaemon(true); thread.setPriority(Thread.MIN_PRIORITY); return thread;
    });
    public record Profile(String id, String name, List<JsonElement> slots) {}
    private static volatile List<Profile> profiles = List.of();
    private static volatile boolean ready, busy;
    private static volatile String error = "";
    private static Path file;
    private InventoryLayoutStore() {}
    public static void initialize(Path configDir) {
        if (file != null) return;
        file = configDir.resolve("bloodhelper/inventory-layouts.json");
        IO.execute(() -> {
            try {
                if (Files.exists(file)) {
                    if (Files.size(file) > MAX_BYTES) throw new IllegalArgumentException("File too large");
                    profiles = decodeProfiles(Files.readString(file));
                }
            } catch (Exception e) {
                error = "inventory-layouts.json";
                org.slf4j.LoggerFactory.getLogger("BloodHelper inventory").warn("Cannot read inventory profiles; original file retained", e);
            } finally { ready = true; }
        });
    }
    static List<Profile> decodeProfiles(String text) {
        var root = JsonParser.parseString(text).getAsJsonObject();
        int version = root.get("version").getAsInt();
        if (version != 1 && version != 2) throw new IllegalArgumentException("Unknown version");
        List<Profile> loaded = new ArrayList<>();
        Set<String> names = new HashSet<>(), ids = new HashSet<>();
        for (var element : root.getAsJsonArray("profiles")) {
            var p = element.getAsJsonObject();
            String id = p.get("id").getAsString(), name = validName(p.get("name").getAsString());
            var slots = p.getAsJsonArray("slots");
            if (loaded.size() >= LIMIT || !(slots.size() == 36 || version == 2 && slots.size() == 41) || id.length() > 64
                    || !ids.add(id) || !names.add(name.toLowerCase(Locale.ROOT)))
                throw new IllegalArgumentException("Invalid profile");
            List<JsonElement> items = new ArrayList<>();
            for (var slot : slots) {
                if (!slot.isJsonNull() && !slot.isJsonObject()) throw new IllegalArgumentException("Invalid item");
                items.add(slot.deepCopy());
            }
            loaded.add(new Profile(id, name, List.copyOf(items)));
        }
        return List.copyOf(loaded);
    }
    public static List<Profile> profiles() { return profiles; }
    public static boolean ready() { return ready; }
    public static boolean busy() { return busy; }
    public static String error() { return error; }
    public static String validName(String name) {
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty() || clean.length() > 32 || clean.codePoints().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid profile name");
        return clean;
    }
    public static Profile named(String name) {
        return profiles.stream().filter(p -> p.name.equalsIgnoreCase(name.strip())).findFirst().orElse(null);
    }
    public static void save(String name, List<JsonElement> slots, Consumer<Boolean> done) {
        if (!ready || busy || !error.isEmpty() || slots.size() != 41) { done.accept(false); return; }
        name = validName(name);
        var previous = named(name);
        if (previous == null && profiles.size() >= LIMIT) { done.accept(false); return; }
        List<Profile> next = new ArrayList<>(profiles);
        if (previous != null) next.remove(previous);
        next.add(new Profile(previous == null ? UUID.randomUUID().toString() : previous.id, name,
                slots.stream().map(JsonElement::deepCopy).toList()));
        persist(next, done);
    }
    public static void delete(Profile profile, Consumer<Boolean> done) {
        if (!ready || busy || !error.isEmpty()) { done.accept(false); return; }
        List<Profile> next = new ArrayList<>(profiles);
        if (!next.remove(profile)) { done.accept(false); return; }
        persist(next, done);
    }
    public static void close() {
        IO.shutdown();
        try { IO.awaitTermination(2, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    private static void persist(List<Profile> next, Consumer<Boolean> done) {
        busy = true;
        IO.execute(() -> {
            boolean success = false;
            try {
                var root = new JsonObject(); root.addProperty("version", 2); root.add("profiles", JSON.toJsonTree(next));
                byte[] bytes = JSON.toJson(root).getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Profiles too large");
                Files.createDirectories(file.getParent());
                // Preserve the old format before the first successful user save upgrades it.
                Path legacyBackup = file.resolveSibling("inventory-layouts.v1.backup.json");
                if (Files.exists(file) && !Files.exists(legacyBackup)
                        && JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("version").getAsInt() == 1)
                    Files.copy(file, legacyBackup);
                Path temp = Files.createTempFile(file.getParent(), "inventory-layouts-", ".tmp");
                try {
                    Files.write(temp, bytes);
                    try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temp); }
                profiles = List.copyOf(next); success = true;
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger("BloodHelper inventory").warn("Cannot save inventory profiles", e);
            } finally { busy = false; }
            boolean result = success;
            Minecraft.getInstance().execute(() -> done.accept(result));
        });
    }
}
