package ru.bloodhelper.client.lyrics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldLyricWordsTest {
    @Test void firstWordStartsAtTheActualCueIncludingZero() {
        var words=WorldLyricWords.cues("Мы снова здесь",0,4000,true);
        assertEquals(0,words.getFirst().reveal());assertEquals(3,words.size());
        assertTrue(words.get(1).reveal()>words.getFirst().reveal());assertTrue(words.getLast().reveal()<4000);
    }
    @Test void negativePrerollAndUnicodeRemainIntact() {
        var words=WorldLyricWords.cues("😀 日本語",-100,900,true);
        assertEquals("😀",words.getFirst().text());assertEquals(-100,words.getFirst().reveal());
        assertEquals(112,words.get(1).reveal());assertEquals("日本語",words.get(1).text());
    }
    @Test void wholeLinesAndEmptyCuesNeverGetArtificialWords() {
        assertEquals(1,WorldLyricWords.cues("Первая строка",500,1500,false).size());
        assertTrue(WorldLyricWords.cues("",0,3000,true).isEmpty());assertTrue(WorldLyricWords.cues("Текст",4,4,true).isEmpty());
    }
    @Test void untrustedLongLinesHaveABoundedWordAndCharacterCount() {
        var words=WorldLyricWords.cues("😀 word ".repeat(10000),0,9000,true);
        assertTrue(words.size()<=48);assertTrue(words.stream().mapToInt(w->w.text().codePointCount(0,w.text().length())).sum()<=512);
    }
}
