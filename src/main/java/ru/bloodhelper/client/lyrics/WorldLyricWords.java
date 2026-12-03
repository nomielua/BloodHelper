package ru.bloodhelper.client.lyrics;

import java.util.ArrayList;
import java.util.List;

/** Source word timing when present; a line-only source appears together. */
public final class WorldLyricWords {
    public record Cue(String text, long reveal) {}
    private WorldLyricWords() {}
    public static List<Cue> cues(LyricLine line,long end,boolean split) {
        if(split&&line.wordTimed())return line.words().stream().limit(48).map(w->new Cue(line.text().substring(w.start(),w.end()),w.startMs())).toList();
        // A line-timed source reveals the complete line together. Do not fabricate karaoke timings.
        return cues(line.text(),line.timestampMs(),end,split).stream().map(c->new Cue(c.text(),line.timestampMs())).toList();
    }
    public static List<Cue> cues(String text, long start, long end, boolean split) {
        if (text == null || text.isBlank() || end <= start) return List.of();
        String bounded = text.codePoints().limit(512).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        String[] parts = split ? bounded.strip().split("\\s+", 48) : new String[]{bounded.strip()};
        int total = Math.max(1, java.util.Arrays.stream(parts).mapToInt(s -> s.codePointCount(0,s.length())).sum()), before = 0;
        List<Cue> result = new ArrayList<>();
        for (String part : parts) {
            result.add(new Cue(part, start + (long)((end-start)*.85*before/total)));
            before += part.codePointCount(0,part.length());
        }
        return List.copyOf(result);
    }
}
