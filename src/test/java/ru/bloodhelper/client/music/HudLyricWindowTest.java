package ru.bloodhelper.client.music;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.lyrics.LrcParser;

class HudLyricWindowTest {
    @Test void windowAdvancesAndNeverExceedsThreeLines() {
        var lines = LrcParser.parse("[00:01]One\n[00:02]Two\n[00:03]Three\n[00:04]Four");
        assertEquals(List.of("One"), HudLyricWindow.at(lines, 1000, 1));
        assertEquals(List.of("Two", "Three"), HudLyricWindow.at(lines, 2000, 2));
        assertEquals(List.of("One", "Two", "Three"), HudLyricWindow.at(lines, 1500, 999));
        assertEquals(List.of("Four"), HudLyricWindow.at(lines, 4000, 3));
    }
    @Test void instrumentalGapsAndPrerollDoNotShowStaleOrPrematureLyrics() {
        var lines = LrcParser.parse("[00:01]One\n[00:02]\n[00:03]Three");
        assertEquals(List.of(), HudLyricWindow.at(lines, 999, 3));
        assertEquals(List.of("One"), HudLyricWindow.at(lines, 1000, 3));
        assertEquals(List.of(), HudLyricWindow.at(lines, 2000, 3));
        assertEquals(List.of("Three"), HudLyricWindow.at(lines, 3000, 3));
    }
}
