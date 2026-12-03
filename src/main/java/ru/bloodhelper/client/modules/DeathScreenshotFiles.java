package ru.bloodhelper.client.modules;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.regex.Pattern;

/** The gallery accepts only this module's names beneath its dedicated directory. */
public final class DeathScreenshotFiles {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss-SSS");
    private static final Pattern OWNED = Pattern.compile("death-[0-9]{8}-[0-9]{6}-[0-9]{3}-[a-f0-9]{32}\\.png");
    public record Entry(String filename, Instant time) {}
    private DeathScreenshotFiles() {}

    public static String filename(Instant instant, UUID id) {
        return "death-" + DATE.format(instant.atOffset(ZoneOffset.UTC)) + "-"
                + id.toString().replace("-", "") + ".png";
    }
    public static boolean owned(String filename) { return filename != null && OWNED.matcher(filename).matches(); }
    public static Path directory(Path gameDirectory) {
        return gameDirectory.toAbsolutePath().normalize().resolve("screenshots/bloodhelper/deaths");
    }
    public static Path resolve(Path gameDirectory, String filename) {
        if (!owned(filename)) throw new IllegalArgumentException("Invalid death screenshot name");
        return directory(gameDirectory).resolve(filename);
    }
    public static Path ensureDirectory(Path gameDirectory) throws IOException {
        Path current = gameDirectory.toAbsolutePath().normalize();
        for (String name : List.of("screenshots", "bloodhelper", "deaths")) {
            current = current.resolve(name);
            if (Files.isSymbolicLink(current)) throw new IOException("Screenshot directory is a symbolic link");
            Files.createDirectories(current);
        }
        return current;
    }
    private static void verifyParents(Path gameDirectory) throws IOException {
        Path current = gameDirectory.toAbsolutePath().normalize();
        for (String name : List.of("screenshots", "bloodhelper", "deaths")) {
            current = current.resolve(name);
            if (Files.isSymbolicLink(current)) throw new IOException("Screenshot directory is a symbolic link");
        }
    }
    public static List<Entry> list(Path gameDirectory, int limit) throws IOException {
        verifyParents(gameDirectory);
        Path dir = directory(gameDirectory);
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) return List.of();
        int maximum = Math.clamp(limit, 1, 200);
        PriorityQueue<Entry> latest = new PriorityQueue<>(Comparator.comparing(Entry::filename));
        try (var paths = Files.newDirectoryStream(dir)) {
            for (Path path : paths) {
                String name = path.getFileName().toString();
                if (!owned(name) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    Instant date = LocalDateTime.parse(name.substring(6, 25), DATE).toInstant(ZoneOffset.UTC);
                    latest.add(new Entry(name, date));
                    if (latest.size() > maximum) latest.remove();
                } catch (RuntimeException ignored) { /* A malformed date is not an owned screenshot. */ }
            }
        }
        List<Entry> result = new ArrayList<>(latest);
        result.sort(Comparator.comparing(Entry::filename).reversed());
        return List.copyOf(result);
    }
    /** Bounds-check the PNG header before its pixels are allocated by NativeImage. */
    public static Path readable(Path gameDirectory, String filename) throws IOException {
        verifyParents(gameDirectory);
        Path file = resolve(gameDirectory, filename);
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > 96L * 1024 * 1024)
            throw new IOException("Screenshot unavailable or too large");
        try (var data = new DataInputStream(Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS))) {
            if (data.readLong() != 0x89504e470d0a1a0aL || data.readInt() != 13 || data.readInt() != 0x49484452)
                throw new IOException("Invalid PNG screenshot");
            int width = data.readInt(), height = data.readInt();
            if (width < 1 || height < 1 || width > 16384 || height > 16384 || (long)width * height > 67_108_864L)
                throw new IOException("Screenshot dimensions are too large");
        }
        return file;
    }
}
