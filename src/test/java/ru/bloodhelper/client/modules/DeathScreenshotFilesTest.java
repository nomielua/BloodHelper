package ru.bloodhelper.client.modules;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DeathScreenshotFilesTest {
    @TempDir Path game;
    private static final UUID ID = UUID.fromString("bb26af11-a5de-45ce-abc9-0e26fe854cbd");
    private static final Instant TIME = Instant.parse("2026-10-14T03:04:05.006Z");

    @Test void namesContainNoPlayerOrServerDataAndResolveOnlyWithinOwnedDirectory() {
        String filename = DeathScreenshotFiles.filename(TIME, ID);
        assertEquals("death-20261014-030405-006-bb26af11a5de45ceabc90e26fe854cbd.png", filename);
        assertTrue(DeathScreenshotFiles.owned(filename));
        assertEquals(game.resolve("screenshots/bloodhelper/deaths").resolve(filename), DeathScreenshotFiles.resolve(game, filename));
        assertNotEquals(filename, DeathScreenshotFiles.filename(TIME, UUID.randomUUID()));
        for (String invalid : new String[]{"../../outside.png", "/tmp/test.png", "C:\\test.png", "2026-10-14.png",
                filename + "/../x", "../" + filename, filename + ".tmp", "death-foo.png"}) {
            assertFalse(DeathScreenshotFiles.owned(invalid));
            assertThrows(IllegalArgumentException.class, () -> DeathScreenshotFiles.resolve(game, invalid));
        }
        assertFalse(DeathScreenshotFiles.owned(null));
    }
    @Test void listingIsNewestFirstBoundedAndNeverRemovesOlderOrUnrelatedFiles() throws Exception {
        Path directory = DeathScreenshotFiles.ensureDirectory(game);
        for (int i = 0; i < 5; i++) Files.writeString(directory.resolve(DeathScreenshotFiles.filename(TIME.plusSeconds(i), ID)), "image");
        Path unrelated = Files.writeString(directory.resolve("my-screenshot.png"), "keep");
        Path temporary = Files.writeString(directory.resolve(".death-incomplete.tmp"), "keep");
        var entries = DeathScreenshotFiles.list(game, 2);
        assertEquals(2, entries.size());
        assertEquals(TIME.plusSeconds(4), entries.getFirst().time());
        assertEquals(TIME.plusSeconds(3), entries.getLast().time());
        assertTrue(Files.exists(unrelated)); assertTrue(Files.exists(temporary));
        try (var all = Files.list(directory)) { assertEquals(7, all.count()); }
    }
    @Test void absentDirectoryDoesNotGetCreatedByOpeningGallery() throws Exception {
        assertTrue(DeathScreenshotFiles.list(game, 100).isEmpty());
        assertFalse(Files.exists(game.resolve("screenshots")));
    }
    @Test void symlinkDirectoryAndFilesCannotEscapeGallery() throws Exception {
        Path outside = Files.createDirectory(game.resolve("outside"));
        Files.createSymbolicLink(game.resolve("screenshots"), outside);
        assertThrows(IOException.class, () -> DeathScreenshotFiles.ensureDirectory(game));
        assertThrows(IOException.class, () -> DeathScreenshotFiles.list(game, 100));
        Files.delete(game.resolve("screenshots"));
        Path directory = DeathScreenshotFiles.ensureDirectory(game);
        Path foreign = Files.writeString(outside.resolve("user.png"), "keep");
        String name = DeathScreenshotFiles.filename(TIME, ID);
        Files.createSymbolicLink(directory.resolve(name), foreign);
        assertTrue(DeathScreenshotFiles.list(game, 100).isEmpty());
        assertThrows(IOException.class, () -> DeathScreenshotFiles.readable(game, name));
        assertEquals("keep", Files.readString(foreign));
    }
    @Test void pixelDimensionsAreCheckedBeforeNativeDecoding() throws Exception {
        DeathScreenshotFiles.ensureDirectory(game);
        String filename = DeathScreenshotFiles.filename(TIME, ID);
        Path file = DeathScreenshotFiles.resolve(game, filename);
        header(file, 1920, 1080);
        assertEquals(file, DeathScreenshotFiles.readable(game, filename));
        header(file, Integer.MAX_VALUE, 1080);
        assertThrows(IOException.class, () -> DeathScreenshotFiles.readable(game, filename));
        header(file, 16384, 16384);
        assertThrows(IOException.class, () -> DeathScreenshotFiles.readable(game, filename));
        header(file, 0, 1080);
        assertThrows(IOException.class, () -> DeathScreenshotFiles.readable(game, filename));
        Files.writeString(file, "not an image");
        assertThrows(IOException.class, () -> DeathScreenshotFiles.readable(game, filename));
    }
    private static void header(Path file, int width, int height) throws Exception {
        try (var data = new DataOutputStream(Files.newOutputStream(file))) {
            data.writeLong(0x89504e470d0a1a0aL); data.writeInt(13); data.writeInt(0x49484452);
            data.writeInt(width); data.writeInt(height);
        }
    }
}
