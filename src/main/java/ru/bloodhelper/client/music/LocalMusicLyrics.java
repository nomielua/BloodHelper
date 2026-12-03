package ru.bloodhelper.client.music;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import ru.bloodhelper.client.lyrics.LrcParser;
import ru.bloodhelper.client.lyrics.LyricLine;

/** Adjacent LRC files stay on the computer and never trigger a provider request. */
public final class LocalMusicLyrics {
    public record Lyrics(String track, List<LyricLine> lines) {}
    private static volatile Lyrics current;
    private LocalMusicLyrics() {}
    static void load(LocalMusicLibrary.Track track) {
        Path audio = track.file(); String name = audio.getFileName().toString();
        Path lrc = audio.resolveSibling(name.substring(0, name.lastIndexOf('.')) + ".lrc");
        List<LyricLine> lines = List.of();
        try {
            if (Files.isRegularFile(lrc) && Files.size(lrc) <= 1_048_576)
                lines = LrcParser.parse(Files.readString(lrc, StandardCharsets.UTF_8));
        } catch (Exception ignored) { /* Playback remains available if the optional sidecar is invalid. */ }
        current = new Lyrics(track.id(), lines);
    }
    public static Lyrics forTrack(String token) {
        Lyrics value = current; return value != null && value.track.equals(token) ? value : null;
    }
}
