package ru.bloodhelper.client.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Local paths only. Track identity survives moves, renames and library reordering. */
public final class LocalMusicLibrary {
    public static final int MAX_TRACKS = 1024;
    private static final long MAX_FILE = 512L * 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public record Track(String id, String path, String title, String fingerprint, long size, boolean favorite) {
        public Path file() { return Path.of(path); }
        Track moved(Path file) { return new Track(id, file.toString(), title, fingerprint, size, favorite); }
        Track named(String value) { return new Track(id, path, cleanTitle(value), fingerprint, size, favorite); }
        Track saved() { return new Track(id, path, title, fingerprint, size, true); }
    }
    public record ImportResult(int added, int skipped) {}
    public record RelinkResult(int restored, int missing) {}
    private record Stored(int version, double volume, List<Track> tracks) {}
    private final Path storage;
    private volatile List<Track> tracks = List.of();
    private volatile double volume = .7;
    public LocalMusicLibrary(Path storage) { this.storage = storage; }
    public List<Track> tracks() { return tracks; }
    public double volume() { return volume; }
    public Track find(String id) { return tracks.stream().filter(t -> t.id().equals(id)).findFirst().orElse(null); }

    /** Invalid data is never silently overwritten. Caller shows an error and disables edits. */
    public synchronized void load() throws IOException {
        if (!Files.exists(storage)) return;
        if (Files.size(storage) > 2 * 1024 * 1024) throw new IOException("Library file is too large");
        try {
            Stored data = JSON.fromJson(Files.readString(storage, StandardCharsets.UTF_8), Stored.class);
            if (data == null || data.version != 1 || data.tracks == null || data.tracks.size() > MAX_TRACKS)
                throw new IllegalArgumentException("Invalid library");
            Set<String> ids = new HashSet<>();
            for (Track track : data.tracks) {
                if (track == null || track.id == null || !track.id.matches("[a-f0-9]{32}") || !ids.add(track.id)
                        || track.fingerprint == null || !track.fingerprint.matches("[a-f0-9]{64}")
                        || track.path == null || !Path.of(track.path).isAbsolute() || track.size <= 0 || track.size > MAX_FILE
                        || track.title == null || !cleanTitle(track.title).equals(track.title))
                    throw new IllegalArgumentException("Invalid track");
            }
            tracks = List.copyOf(data.tracks);
            volume = Double.isFinite(data.volume) ? Math.clamp(data.volume, 0, 1) : .7;
        } catch (RuntimeException invalid) { throw new IOException("Could not read music library; original file preserved", invalid); }
    }

    public synchronized ImportResult add(Collection<Path> files) throws IOException {
        List<Track> next = new ArrayList<>(tracks);
        Set<Path> known = new HashSet<>();
        for (Track track : next) known.add(track.file().toAbsolutePath().normalize());
        int added = 0, skipped = 0;
        for (Path value : files) {
            if (next.size() >= MAX_TRACKS) { skipped++; continue; }
            try {
                Path file = value.toRealPath();
                long size = Files.size(file);
                if (!supported(file) || size <= 0 || size > MAX_FILE || !Files.isRegularFile(file) || !known.add(file)) { skipped++; continue; }
                String title = file.getFileName().toString(); title = title.substring(0, title.lastIndexOf('.'));
                next.add(new Track(UUID.randomUUID().toString().replace("-", ""), file.toString(), cleanTitle(title), fingerprint(file), size, false));
                added++;
            } catch (IOException | IllegalArgumentException invalid) { skipped++; }
        }
        if (added > 0) commit(next, volume);
        return new ImportResult(added, skipped);
    }
    public static boolean supported(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".ogg");
    }
    /** Bounded traversal never follows directory symlinks. */
    public static List<Path> folderFiles(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) throw new IOException("Choose an existing folder");
        try (var walk = Files.walk(folder, 12)) {
            return walk.limit(20_000).filter(Files::isRegularFile).filter(LocalMusicLibrary::supported)
                    .sorted().limit(MAX_TRACKS * 4L).toList();
        }
    }
    public synchronized void rename(String id, String title) throws IOException {
        Track track = required(id); replace(track.named(title));
    }
    public synchronized void favorite(String id) throws IOException { replace(required(id).saved()); }
    public synchronized void remove(String id) throws IOException {
        required(id); commit(tracks.stream().filter(t -> !t.id.equals(id)).toList(), volume);
    }
    public synchronized void volume(double value) throws IOException {
        if (Double.isFinite(value)) commit(tracks, Math.clamp(value, 0, 1));
    }
    public synchronized void relink(String id, Path candidate) throws IOException {
        Track track = required(id); Path file = candidate.toRealPath();
        if (!supported(file) || !Files.isRegularFile(file) || Files.size(file) != track.size || !fingerprint(file).equals(track.fingerprint))
            throw new IOException("Selected file does not match the original track");
        replace(track.moved(file));
    }
    /** Compare content, not filenames: unrelated same-named songs cannot replace a track. */
    public synchronized RelinkResult relinkFolder(Path folder) throws IOException {
        Set<Long> sizes = new HashSet<>();
        for (Track track : tracks) if (!Files.isRegularFile(track.file())) sizes.add(track.size);
        Map<String, Path> candidates = new HashMap<>();
        for (Path file : folderFiles(folder)) {
            try { if (sizes.contains(Files.size(file))) candidates.putIfAbsent(fingerprint(file), file.toRealPath()); }
            catch (IOException ignored) { /* A single inaccessible file does not discard other matches. */ }
        }
        List<Track> next = new ArrayList<>(); int restored = 0, missing = 0;
        for (Track track : tracks) {
            if (!Files.isRegularFile(track.file())) {
                Path match = candidates.get(track.fingerprint);
                if (match != null) { track = track.moved(match); restored++; } else missing++;
            }
            next.add(track);
        }
        if (restored > 0) commit(next, volume);
        return new RelinkResult(restored, missing);
    }
    private Track required(String id) throws IOException {
        Track result = find(id); if (result == null) throw new IOException("Track no longer exists"); return result;
    }
    private void replace(Track replacement) throws IOException {
        commit(tracks.stream().map(t -> t.id.equals(replacement.id) ? replacement : t).toList(), volume);
    }
    private void commit(List<Track> next, double nextVolume) throws IOException {
        Files.createDirectories(storage.getParent());
        Path temp = Files.createTempFile(storage.getParent(), "local-music-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(new Stored(1, nextVolume, next)), StandardCharsets.UTF_8);
            try { Files.move(temp, storage, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temp, storage, StandardCopyOption.REPLACE_EXISTING); }
            tracks = List.copyOf(next); volume = nextVolume;
        } finally { Files.deleteIfExists(temp); }
    }
    static String fingerprint(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream stream = Files.newInputStream(path)) {
                byte[] buffer = new byte[65536]; long read = 0; int count;
                while ((count = stream.read(buffer)) >= 0) {
                    read += count; if (read > MAX_FILE) throw new IOException("Track exceeds 512 MiB");
                    digest.update(buffer, 0, count);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    static String cleanTitle(String value) {
        String clean = value == null ? "" : value.replaceAll("[\\p{Cntrl}\\p{Cf}]|§.", "").strip();
        if (clean.isEmpty()) throw new IllegalArgumentException("Enter a track name");
        return clean.codePoints().limit(120).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }
}
