package ru.bloodhelper.client.music;

import java.util.ArrayList;
import java.util.List;
import ru.bloodhelper.client.lyrics.LrcParser;
import ru.bloodhelper.client.lyrics.LyricLine;

/** Current cue followed by upcoming cues. Explicit instrumental gaps do not show stale words. */
public final class HudLyricWindow {
    private HudLyricWindow() {}
    public static List<String> at(List<LyricLine> lines, long time, int count) {
        int active = LrcParser.indexAt(lines, time);
        if (active < 0 || lines.get(active).text().isBlank()) return List.of();
        List<String> result = new ArrayList<>();
        for (int i = active; i < lines.size() && result.size() < Math.clamp(count, 1, 3); i++) {
            if (lines.get(i).text().isBlank()) break;
            result.add(lines.get(i).text());
        }
        return List.copyOf(result);
    }
}
