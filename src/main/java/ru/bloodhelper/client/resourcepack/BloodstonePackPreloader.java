package ru.bloodhelper.client.resourcepack;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Downloads bytes only. Minecraft still decides ordering, activation and server feedback on join. */
public final class BloodstonePackPreloader {
    public enum State { IDLE, DOWNLOADING, READY, ERROR }
    public record Status(State state, int ready, double progress) {}
    private record Source(String key, String url, String sha256, String sha1Prefix) {}
    private record Entry(String key, String url, String sha1, String sha256, String etag, long modified) {}
    private static final String HOST = "http://resources2.bloodstone.boo:8880/";
    private static final String RELEASE = "https://api.github.com/repos/Trard/bloodstone3/releases/latest";
    private static final String MODEL_FALLBACK = "BetterModel-hub2-1461e15f0193.zip";
    private static final long MAX_PACK = 64L * 1024 * 1024;
    private static final Gson JSON = new Gson();
    private static final Map<String, Path> VERIFIED = new ConcurrentHashMap<>();
    private static final Map<String, Entry> entries = new HashMap<>(); // worker only
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "BloodHelper pack preload"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t;
    });
    private static final Pattern MODEL = Pattern.compile("href=\"(BetterModel-hub2-([a-f0-9]{12,40})\\.zip)\"[^\\r\\n]*?</a>\\s+(\\d{2}-[A-Za-z]{3}-\\d{4} \\d{2}:\\d{2})");
    private static final DateTimeFormatter INDEX_DATE = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm", Locale.ENGLISH);
    private static volatile boolean enabled;
    private static volatile long generation;
    private static volatile HttpURLConnection active;
    private static volatile Status status = new Status(State.IDLE, 0, 0);
    private static Path directory;
    private static boolean loaded;

    private BloodstonePackPreloader() {}
    public static void initialize(Path gameDirectory) { directory = gameDirectory.resolve("config/bloodhelper/pack-cache"); }
    public static Status status() { return status; }

    public static synchronized void settingsChanged(boolean value) {
        if (directory == null || enabled == value) return;
        enabled = value; long token = ++generation;
        if (!value) {
            HttpURLConnection connection = active;
            if (connection != null) connection.disconnect();
            status = new Status(State.IDLE, 0, 0);
        } else {
            status = new Status(State.DOWNLOADING, 0, 0);
            WORKER.execute(() -> preload(token));
        }
    }

    /** No hashing, scanning or disk reads on the render/network thread. Only previously verified content. */
    public static Path cached(String hash) {
        return hash != null && hash.matches("(?i)[a-f0-9]{40}") ? VERIFIED.get(hash.toLowerCase(Locale.ROOT)) : null;
    }

    private static void preload(long token) {
        int ready = 0;
        try {
            check(token); Files.createDirectories(directory);
            if (!loaded) { loadIndex(token); loaded = true; }
            for (String key : List.of("bloodstone", "bettermodel")) {
                check(token);
                try {
                    Source source = key.equals("bloodstone") ? bloodstone(token) : betterModel(token);
                    download(source, token, ready);
                    ready++;
                } catch (IOException error) {
                    check(token);
                    // A network failure does not discard a verified previous version.
                    Entry old = entries.get(key);
                    if (old != null && VERIFIED.containsKey(old.sha1())) ready++;
                    org.slf4j.LoggerFactory.getLogger("BloodHelper/Packs").debug("Could not refresh {} resource pack", key, error);
                }
                status = new Status(State.DOWNLOADING, ready, ready / 2.0);
            }
            check(token);
            status = new Status(ready == 2 ? State.READY : State.ERROR, ready, ready / 2.0);
        } catch (IOException ignored) {
            if (enabled && token == generation) status = new Status(State.ERROR, ready, ready / 2.0);
        }
    }

    private static Source bloodstone(long token) throws IOException {
        try {
            var release = JsonParser.parseString(text(RELEASE, token)).getAsJsonObject();
            for (var item : release.getAsJsonArray("assets")) {
                var asset = item.getAsJsonObject();
                if (!"BloodStone.zip".equals(asset.get("name").getAsString())) continue;
                String url = asset.get("browser_download_url").getAsString();
                if (!url.startsWith("https://github.com/Trard/bloodstone3/releases/download/")) continue;
                String digest = asset.has("digest") && !asset.get("digest").isJsonNull() ? asset.get("digest").getAsString() : "";
                return new Source("bloodstone", url, digest.matches("sha256:[a-f0-9]{64}") ? digest.substring(7) : "", "");
            }
        } catch (IOException | RuntimeException ignored) { check(token); }
        return new Source("bloodstone", HOST + "BloodStone.zip", "", "");
    }

    private static Source betterModel(long token) throws IOException {
        String filename = MODEL_FALLBACK, prefix = "1461e15f0193";
        try {
            var matcher = MODEL.matcher(text(HOST, token));
            LocalDateTime latest = LocalDateTime.MIN;
            while (matcher.find()) {
                LocalDateTime time = LocalDateTime.parse(matcher.group(3), INDEX_DATE);
                if (time.isAfter(latest)) { latest = time; filename = matcher.group(1); prefix = matcher.group(2); }
            }
        } catch (IOException | RuntimeException ignored) {
            check(token);
            Entry previous = entries.get("bettermodel");
            if (previous != null) return new Source("bettermodel", previous.url(), previous.sha256(), previous.sha1());
        }
        return new Source("bettermodel", HOST + filename, "", prefix);
    }

    private static void download(Source source, long token, int complete) throws IOException {
        Entry old = entries.get(source.key());
        boolean available = old != null && VERIFIED.containsKey(old.sha1()) && source.url().equals(old.url());
        // Hashed BetterModel names and GitHub's SHA-256 identify immutable contents.
        if (available && ((!source.sha256().isEmpty() && source.sha256().equals(old.sha256()))
                || !source.sha1Prefix().isEmpty() && old.sha1().startsWith(source.sha1Prefix()))) return;
        HttpURLConnection connection = connect(source.url(), token, available ? old : null);
        Path temporary = null;
        try {
            int code = connection.getResponseCode();
            if (code == 304 && available) return;
            if (code != 200) throw new IOException("HTTP " + code);
            long expected = connection.getContentLengthLong();
            if (expected > MAX_PACK) throw new IOException("Pack too large");
            MessageDigest sha1 = digest("SHA-1"), sha256 = digest("SHA-256");
            temporary = Files.createTempFile(directory, "pack-", ".part");
            long bytes = 0, started = System.nanoTime();
            try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[32 * 1024];
                for (int count; (count = in.read(buffer)) != -1;) {
                    check(token); bytes += count;
                    if (bytes > MAX_PACK) throw new IOException("Pack too large");
                    out.write(buffer, 0, count); sha1.update(buffer, 0, count); sha256.update(buffer, 0, count);
                    double part = expected > 0 ? Math.min(1, bytes / (double) expected) : 0;
                    status = new Status(State.DOWNLOADING, complete, (complete + part) / 2.0);
                    // Cap background traffic to 2 MiB/s; do not compete with a game download or voice chat.
                    long wait = bytes * 1_000_000_000L / (2 * 1024 * 1024) - (System.nanoTime() - started);
                    if (wait > 0) try { Thread.sleep(Math.min(40, wait / 1_000_000)); }
                    catch (InterruptedException stopped) { Thread.currentThread().interrupt(); throw new IOException("Stopped", stopped); }
                }
            }
            check(token);
            String hash = HexFormat.of().formatHex(sha1.digest()), hash256 = HexFormat.of().formatHex(sha256.digest());
            if ((!source.sha256().isEmpty() && !hash256.equals(source.sha256())) || !hash.startsWith(source.sha1Prefix()))
                throw new IOException("Resource pack hash mismatch");
            validateZip(temporary);
            Path destination = directory.resolve(hash + ".zip");
            try { Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException error) { Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING); }
            temporary = null;
            Entry entry = new Entry(source.key(), source.url(), hash, hash256, connection.getHeaderField("ETag"), connection.getLastModified());
            entries.put(source.key(), entry); VERIFIED.put(hash, destination); saveIndex();
        } finally {
            if (temporary != null) Files.deleteIfExists(temporary);
            connection.disconnect(); if (active == connection) active = null;
        }
    }

    private static HttpURLConnection connect(String url, long token, Entry previous) throws IOException {
        throw new IOException("offline_edition");
    }

    private static String text(String url, long token) throws IOException {
        HttpURLConnection connection = connect(url, token, null);
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Metadata HTTP " + connection.getResponseCode());
            try (InputStream in = connection.getInputStream()) {
                byte[] bytes = in.readNBytes(256 * 1024 + 1); check(token);
                if (bytes.length > 256 * 1024) throw new IOException("Metadata too large");
                return new String(bytes, StandardCharsets.UTF_8);
            }
        } finally { connection.disconnect(); if (active == connection) active = null; }
    }

    private static void loadIndex(long token) throws IOException {
        Path path = directory.resolve("index.json");
        if (!Files.isRegularFile(path) || Files.size(path) > 16 * 1024) return;
        try {
            Entry[] stored = JSON.fromJson(Files.readString(path), Entry[].class);
            if (stored == null || stored.length > 2) return;
            for (Entry entry : stored) {
                check(token);
                if (entry == null || !("bloodstone".equals(entry.key()) || "bettermodel".equals(entry.key()))
                        || entry.sha1() == null || !entry.sha1().matches("[a-f0-9]{40}") || entry.sha256() == null
                        || !entry.sha256().matches("[a-f0-9]{64}") || !allowedSource(entry.url())) continue;
                Path pack = directory.resolve(entry.sha1() + ".zip");
                if (!Files.isRegularFile(pack) || Files.size(pack) > MAX_PACK) continue;
                MessageDigest hash = digest("SHA-1");
                try (InputStream in = Files.newInputStream(pack)) {
                    byte[] buffer = new byte[32 * 1024];
                    for (int n; (n = in.read(buffer)) != -1;) { check(token); hash.update(buffer, 0, n); }
                }
                if (!HexFormat.of().formatHex(hash.digest()).equals(entry.sha1())) continue;
                validateZip(pack); entries.put(entry.key(), entry); VERIFIED.put(entry.sha1(), pack);
            }
            // Cleanup only at first load, before any of our cached files can be applied by Minecraft.
            try (var files = Files.list(directory)) {
                for (Path file : files.limit(64).toList()) {
                    String name = file.getFileName().toString();
                    if (name.matches("[a-f0-9]{40}\\.zip") && !VERIFIED.containsKey(name.substring(0, 40))) Files.deleteIfExists(file);
                    else if (name.startsWith("pack-") && name.endsWith(".part")) Files.deleteIfExists(file);
                }
            }
        } catch (RuntimeException | IOException ignored) { check(token); /* An invalid cache must not prevent downloading. */ }
    }

    private static boolean allowedSource(String url) {
        return url != null && (url.startsWith(HOST) || url.startsWith("https://github.com/Trard/bloodstone3/releases/download/"));
    }

    private static void validateZip(Path path) throws IOException {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            var metadata = zip.getEntry("pack.mcmeta");
            if (metadata == null || metadata.isDirectory() || metadata.getSize() > 64 * 1024 || zip.size() > 50_000)
                throw new IOException("Not a resource pack");
            try (var in = zip.getInputStream(metadata)) {
                byte[] bytes = in.readNBytes(64 * 1024 + 1);
                if (bytes.length > 64 * 1024 || !JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject().has("pack"))
                    throw new IOException("Invalid pack metadata");
            } catch (RuntimeException error) { throw new IOException("Invalid pack metadata", error); }
        }
    }

    private static void saveIndex() throws IOException {
        Path temporary = directory.resolve("index.json.tmp");
        Files.writeString(temporary, JSON.toJson(entries.values()), StandardCharsets.UTF_8);
        try { Files.move(temporary, directory.resolve("index.json"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException error) { Files.move(temporary, directory.resolve("index.json"), StandardCopyOption.REPLACE_EXISTING); }
    }
    private static MessageDigest digest(String algorithm) {
        try { return MessageDigest.getInstance(algorithm); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static void check(long token) throws IOException {
        if (!enabled || token != generation || Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
    }
    public static void close() { settingsChanged(false); WORKER.shutdownNow(); }
}
