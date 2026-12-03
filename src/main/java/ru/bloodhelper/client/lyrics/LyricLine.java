package ru.bloodhelper.client.lyrics;

/** An immutable LRC cue; an empty text is an explicit end-of-lyric marker. */
public record LyricLine(long timestampMs, String text, java.util.List<Word> words) {
    /** UTF-16 text span with actual provider timing, not a guessed share of a line. */
    public record Word(int start, int end, long startMs, long endMs) {}
    public LyricLine(long timestampMs,String text){this(timestampMs,text,java.util.List.of());}
    public LyricLine { words=words==null?java.util.List.of():java.util.List.copyOf(words); }
    public boolean wordTimed(){return !words.isEmpty();}
    public long vocalEndMs(){return words.isEmpty()?Long.MAX_VALUE:words.getLast().endMs();}
}
