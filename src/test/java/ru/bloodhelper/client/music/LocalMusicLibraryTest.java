package ru.bloodhelper.client.music;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalMusicLibraryTest {
    @TempDir Path temp;
    private LocalMusicLibrary library() { return new LocalMusicLibrary(temp.resolve("settings/library.json")); }
    @Test void movedAndRenamedFilesKeepIdentityTitlesFavoritesAndVolume() throws Exception {
        var library = library();
        Path original = temp.resolve("original.mp3"); Files.write(original, new byte[]{1, 2, 3, 4});
        assertEquals(1, library.add(List.of(original)).added());
        String id = library.tracks().getFirst().id();
        library.rename(id, "Моя любимая песня"); library.favorite(id); library.volume(.31);
        Path destination = Files.createDirectories(temp.resolve("moved")).resolve("new-name.mp3");
        Files.move(original, destination);
        var result = library.relinkFolder(destination.getParent());
        assertEquals(1, result.restored()); assertEquals(0, result.missing());
        var reloaded = library(); reloaded.load();
        var track = reloaded.find(id);
        assertEquals("Моя любимая песня", track.title()); assertTrue(track.favorite());
        assertEquals(destination.toRealPath(), track.file()); assertEquals(.31, reloaded.volume());
    }
    @Test void sameNameAndSizeDoNotRelinkAnUnrelatedSong() throws Exception {
        var library = library(); Path original = temp.resolve("track.wav");
        Files.write(original, new byte[]{1, 2, 3}); library.add(List.of(original));
        String id = library.tracks().getFirst().id(); Files.delete(original);
        Path replacement = Files.createDirectories(temp.resolve("other")).resolve("track.wav");
        Files.write(replacement, new byte[]{3, 2, 1});
        assertThrows(java.io.IOException.class, () -> library.relink(id, replacement));
        assertEquals(0, library.relinkFolder(replacement.getParent()).restored());
        assertEquals(original.toAbsolutePath(), library.find(id).file());
    }
    @Test void duplicateImportAndRemovalNeverTouchAudio() throws Exception {
        var library = library(); Path source = temp.resolve("song.OGG"); Files.write(source, new byte[]{8, 9});
        assertEquals(new LocalMusicLibrary.ImportResult(1, 1), library.add(List.of(source, source)));
        assertEquals(1, library.add(List.of(source)).skipped());
        library.remove(library.tracks().getFirst().id()); assertTrue(Files.exists(source)); assertTrue(library.tracks().isEmpty());
    }
    @Test void corruptLibraryIsPreserved() throws Exception {
        Path storage = temp.resolve("settings/library.json"); Files.createDirectories(storage.getParent());
        Files.writeString(storage, "{broken");
        assertThrows(java.io.IOException.class, () -> library().load());
        assertEquals("{broken", Files.readString(storage));
    }
    @Test void renamedTrackRejectsEmptyNamesAndRetainsUnicode() throws Exception {
        var library = library(); Path song = temp.resolve("song.wav"); Files.write(song, new byte[]{1}); library.add(List.of(song));
        String id = library.tracks().getFirst().id();
        assertThrows(IllegalArgumentException.class, () -> library.rename(id, " \n "));
        library.rename(id, "  Ночь 🌙 §c\u0000  "); assertEquals("Ночь 🌙", library.find(id).title());
    }
}
