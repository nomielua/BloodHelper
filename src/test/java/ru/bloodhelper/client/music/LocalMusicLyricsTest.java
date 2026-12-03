package ru.bloodhelper.client.music;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalMusicLyricsTest {
    @TempDir Path temp;
    @Test void loadsOnlyMatchingAdjacentLrcAndKeepsTrackIdentity() throws Exception {
        Path audio = temp.resolve("track.mp3");
        Files.writeString(temp.resolve("track.lrc"), "[00:01]Привет\n[00:02]Мир");
        var track = new LocalMusicLibrary.Track("a".repeat(32), audio.toString(), "Custom title", "b".repeat(64), 1, false);
        LocalMusicLyrics.load(track);
        assertEquals("Привет", LocalMusicLyrics.forTrack(track.id()).lines().getFirst().text());
        assertNull(LocalMusicLyrics.forTrack("c".repeat(32)));
        Files.delete(temp.resolve("track.lrc")); LocalMusicLyrics.load(track);
        assertNotNull(LocalMusicLyrics.forTrack(track.id()));
        assertTrue(LocalMusicLyrics.forTrack(track.id()).lines().isEmpty());
    }
}
