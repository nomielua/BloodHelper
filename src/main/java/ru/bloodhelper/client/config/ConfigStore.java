package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.LoggerFactory;

public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path directory;
    private static ClientConfig current = new ClientConfig();
    private static long revision;
    public static long revision() { return revision; }
    private static String activeProfile = "";
    private static MenuState menuState = new MenuState();
    private record PendingWrite(Path path, String json) {}
    private static final java.util.concurrent.ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "BLOODHELPER settings"); thread.setDaemon(true); return thread;
    });
    private static final AtomicReference<PendingWrite> pending = new AtomicReference<>();
    private static final AtomicBoolean writing = new AtomicBoolean();
    private static volatile PendingWrite lastWritten;
    private ConfigStore() {}
    public static void init(Path configDirectory) {
        flush();
        current = new ClientConfig();
        directory = configDirectory.resolve("bloodhelper");
        ru.bloodhelper.client.hud.NotificationInbox.initialize(directory);
        Path path = directory.resolve("client.json");
        if (Files.isRegularFile(path)) {
            try { current = read(path); }
            catch (Exception error) {
                LoggerFactory.getLogger("BloodHelper").warn("Cannot read config; preserving it as a backup", error);
                try { Files.copy(path, directory.resolve("client-invalid-" + System.currentTimeMillis() + ".json")); }
                catch (IOException ignored) {}
            }
        }
        current.sanitize();
        menuState = new MenuState();
        try {
            Path menuFile = directory.resolve("menu-state.json");
            if (Files.isRegularFile(menuFile) && Files.size(menuFile) <= 32 * 1024) {
                MenuState loaded = GSON.fromJson(Files.readString(menuFile, StandardCharsets.UTF_8), MenuState.class);
                if (loaded != null) menuState = loaded.copy();
            }
        } catch (Exception ignored) { /* A corrupt navigation file must not prevent startup. */ }
        activeProfile = "";
        try {
            Path state = directory.resolve("profile-state.json");
            if (Files.isRegularFile(state) && Files.size(state) <= 1024) {
                String candidate = GSON.fromJson(Files.readString(state, StandardCharsets.UTF_8), String.class);
                if (candidate != null && !candidate.isBlank() && Files.isRegularFile(profile(candidate))) activeProfile = candidate;
            }
        } catch (Exception ignored) { /* Current settings remain valid without the optional library selection. */ }
    }
    public static ClientConfig get() { return current; }
    public static MenuState menuState() { return menuState.copy(); }
    public static synchronized void rememberMenuState(MenuState state) {
        menuState = state.copy();
        if (directory == null) return;
        Path path = directory.resolve("menu-state.json"); String json = GSON.toJson(menuState);
        WRITER.execute(() -> {
            try { writeJson(path, json); }
            catch (IOException error) { LoggerFactory.getLogger("BloodHelper").warn("Could not remember menu navigation", error); }
        });
    }
    /** Snapshot on the client thread; filesystem operations never delay a GUI click. */
    public static synchronized void requestSave() {
        revision++;
        current.sanitize();
        if (directory == null) return;
        pending.set(new PendingWrite(directory.resolve("client.json"), GSON.toJson(current)));
        scheduleWrite();
    }
    private static void scheduleWrite() {
        if (!writing.compareAndSet(false, true)) return;
        WRITER.execute(() -> {
            try {
                PendingWrite next;
                while ((next = pending.getAndSet(null)) != null) {
                    if (next.equals(lastWritten) && Files.isRegularFile(next.path)) continue;
                    try { writeJson(next.path, next.json); lastWritten = next; }
                    catch (IOException error) { LoggerFactory.getLogger("BloodHelper").error("Could not save settings", error); }
                }
            } finally {
                writing.set(false);
                if (pending.get() != null) scheduleWrite();
            }
        });
    }
    public static synchronized void save() { requestSave(); flush(); }
    /** Used at shutdown and explicit disk round trips, never while opening/closing menus. */
    public static void flush() {
        try { do { WRITER.submit(() -> {}).get(); } while (pending.get() != null || writing.get()); }
        catch (InterruptedException error) { Thread.currentThread().interrupt(); }
        catch (java.util.concurrent.ExecutionException error) { throw new IllegalStateException(error); }
    }
    public static synchronized void saveProfile(String name) throws IOException {
        current.sanitize();
        write(profile(name), current);
    }
    public static synchronized boolean loadProfile(String name) {
        try {
            Path source = profile(name);
            // Compatibility for legacy local snapshots; the profile manager uses switchProfile.
            String text = Files.readString(source, StandardCharsets.UTF_8);
            ClientConfig loaded = text.contains("\"bloodhelper-config\"")
                    ? PortableConfigProfile.readStored(source, name).preview(current) : read(source);
            loaded.serverSafeMode = current.serverSafeMode;
            current = loaded; activeProfile = PortableConfigProfile.validName(name); save(); rememberActive(); return true;
        }
        catch (Exception error) { return false; }
    }
    public static synchronized boolean deleteProfile(String name) {
        try {
            boolean deleted = Files.deleteIfExists(profile(name));
            if (deleted && name.equals(activeProfile)) { activeProfile = ""; rememberActive(); }
            return deleted;
        } catch (Exception error) { return false; }
    }
    public static List<String> profiles() {
        if (directory == null) return List.of();
        Path path = directory.resolve("profiles");
        if (!Files.isDirectory(path)) return List.of();
        try (var stream = Files.list(path)) {
            return stream.filter(Files::isRegularFile).map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5))
                    .filter(ConfigStore::validProfileName).sorted(String.CASE_INSENSITIVE_ORDER).limit(256).toList();
        } catch (IOException error) { return List.of(); }
    }
    public static Path appearanceDirectory() throws IOException {
        if (directory == null) throw new IOException("Settings directory unavailable");
        return Files.createDirectories(directory.resolve("appearance"));
    }
    public static List<Path> appearances() throws IOException {
        try (var paths = Files.list(appearanceDirectory())) {
            return paths.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".json"))
                    .sorted().limit(256).toList();
        }
    }
    public static Path exportAppearance() throws IOException {
        String stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").format(java.time.LocalDateTime.now());
        Path destination = appearanceDirectory().resolve("BloodHelper-" + stamp + ".json");
        Files.writeString(destination, AppearancePreset.capture(current).encode(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return destination;
    }
    public static synchronized void applyAppearance(AppearancePreset preset) {
        current = preset.preview(current);
        requestSave();
    }
    public static String activeProfile() { return activeProfile; }
    public static Path profilesDirectory() throws IOException {
        if (directory == null) throw new IOException("Settings directory unavailable");
        return Files.createDirectories(directory.resolve("profiles"));
    }
    public static Path profileImportDirectory() throws IOException {
        if (directory == null) throw new IOException("Settings directory unavailable");
        return Files.createDirectories(directory.resolve("config-imports"));
    }
    public static Path profileExportDirectory() throws IOException {
        if (directory == null) throw new IOException("Settings directory unavailable");
        return Files.createDirectories(directory.resolve("config-exports"));
    }
    public static List<Path> profileImportFiles() throws IOException {
        try (var files = Files.list(profileImportDirectory())) {
            return files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json"))
                    .sorted().limit(64).toList();
        }
    }
    /** A new named copy becomes active; the previous active profile keeps its latest edits. */
    public static synchronized void createProfile(String name) throws IOException {
        name = PortableConfigProfile.validName(name);
        ensureNewName(name);
        current.sanitize();
        if (!activeProfile.isEmpty()) writePortable(activeProfile, current);
        createPortable(profile(name), PortableConfigProfile.capture(name, current).encode());
        activeProfile = name; rememberActive(); requestSave();
    }
    public static synchronized void saveActiveProfile() throws IOException {
        if (activeProfile.isEmpty()) throw new IOException("Create a named config first");
        current.sanitize(); writePortable(activeProfile, current); save();
    }
    /** Parse first, retain the outgoing profile, then replace the live settings in one step. */
    public static synchronized void switchProfile(String name) throws IOException {
        name = PortableConfigProfile.validName(name);
        if (name.equals(activeProfile)) return;
        ClientConfig candidate = PortableConfigProfile.readStored(profile(name), name).preview(current);
        if (activeProfile.isEmpty()) {
            String backup = uniqueName("My settings");
            createPortable(profile(backup), PortableConfigProfile.capture(backup, current).encode());
        } else writePortable(activeProfile, current);
        flush();
        Path live = directory.resolve("client.json");
        String json = GSON.toJson(candidate);
        writeJson(live, json);
        lastWritten = new PendingWrite(live, json);
        current = candidate; activeProfile = name; rememberActive();
    }
    /** Imports add independent copies. They never apply settings or replace an existing file. */
    public static synchronized String importProfile(Path source) throws IOException {
        PortableConfigProfile imported = PortableConfigProfile.read(source);
        String name = uniqueName(imported.name());
        createPortable(profile(name), imported.named(name).encode());
        return name;
    }
    public static synchronized Path exportProfile(String name) throws IOException {
        name = PortableConfigProfile.validName(name);
        PortableConfigProfile portable = name.equals(activeProfile)
                ? PortableConfigProfile.capture(name, current) : PortableConfigProfile.readStored(profile(name), name);
        Path folder = profileExportDirectory();
        for (int suffix = 1; suffix <= 1000; suffix++) {
            Path file = folder.resolve(name + (suffix == 1 ? "" : " " + suffix) + ".json");
            try {
                Files.writeString(file, portable.encode(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                return file;
            } catch (FileAlreadyExistsException collision) { /* Keep every previous export. */ }
        }
        throw new IOException("Too many exported copies");
    }
    public static synchronized void renameProfile(String previous, String next) throws IOException {
        previous = PortableConfigProfile.validName(previous); next = PortableConfigProfile.validName(next);
        if (previous.equals(next)) return;
        ensureNewName(next);
        Path source = profile(previous);
        PortableConfigProfile portable = previous.equals(activeProfile)
                ? PortableConfigProfile.capture(next, current) : PortableConfigProfile.readStored(source, previous).named(next);
        Path target = profile(next);
        createPortable(target, portable.encode());
        try { Files.delete(source); }
        catch (IOException failure) { Files.deleteIfExists(target); throw failure; }
        if (previous.equals(activeProfile)) { activeProfile = next; rememberActive(); }
    }
    private static void writePortable(String name, ClientConfig config) throws IOException {
        writeJson(profile(name), PortableConfigProfile.capture(name, config).encode());
    }
    private static void createPortable(Path path, String json) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }
    private static String uniqueName(String preferred) throws IOException {
        preferred = PortableConfigProfile.validName(preferred);
        if (profiles().size() >= 256) throw new IOException("Config library is full (256)");
        for (int i = 1; i <= 1000; i++) {
            String suffix = i == 1 ? "" : " " + i;
            String name = preferred.substring(0, Math.min(preferred.length(), 40 - suffix.length())).stripTrailing() + suffix;
            if (profiles().stream().noneMatch(existing -> existing.equalsIgnoreCase(name)) && !Files.exists(profile(name))) return name;
        }
        throw new IOException("Could not find a free config name");
    }
    private static void ensureNewName(String name) throws IOException {
        if (profiles().size() >= 256) throw new IOException("Config library is full (256)");
        if (profiles().stream().anyMatch(existing -> existing.equalsIgnoreCase(name)) || Files.exists(profile(name)))
            throw new FileAlreadyExistsException(name);
    }
    private static boolean validProfileName(String name) {
        try { PortableConfigProfile.validName(name); return true; } catch (IllegalArgumentException invalid) { return false; }
    }
    private static void rememberActive() {
        try { writeJson(directory.resolve("profile-state.json"), GSON.toJson(activeProfile)); }
        catch (IOException error) { LoggerFactory.getLogger("BloodHelper").warn("Could not remember active config", error); }
    }
    private static Path profile(String name) {
        String valid = PortableConfigProfile.validName(name);
        if (directory == null) throw new IllegalStateException("Settings directory unavailable");
        return directory.resolve("profiles").resolve(valid + ".json");
    }
    private static ClientConfig read(Path path) throws IOException {
        ClientConfig result = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), ClientConfig.class);
        if (result == null) throw new IOException("Empty config");
        result.sanitize(); return result;
    }
    private static void write(Path path, ClientConfig value) throws IOException {
        writeJson(path, GSON.toJson(value));
    }
    private static void writeJson(Path path, String json) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "settings-", ".tmp");
        try {
            Files.writeString(temporary, json, StandardCharsets.UTF_8);
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
