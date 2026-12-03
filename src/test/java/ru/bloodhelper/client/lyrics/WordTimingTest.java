package ru.bloodhelper.client.lyrics;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.zip.Deflater;
import static org.junit.jupiter.api.Assertions.*;

class WordTimingTest {
    @Test void missingFinalWordEndRemainsUnknownInsteadOfInventingADuration() {
        var line=LrcParser.parse("[00:01]<00:01>hold <00:03>on").getFirst();
        assertEquals(3000,line.words().getLast().startMs());
        assertEquals(Long.MAX_VALUE,line.words().getLast().endMs());
    }
    @Test void enhancedLrcRetainsActualWordTimesAndAppliesOffsetOnce() {
        var line=LrcParser.parse("[offset:200]\n[00:01]<00:01.000>Привет <00:01.700>мир<00:02.200>\n[00:03]Дальше").getFirst();
        assertEquals("Привет мир",line.text());assertEquals(800,line.timestampMs());assertEquals(2,line.words().size());
        assertEquals(800,line.words().getFirst().startMs());assertEquals(1500,line.words().getFirst().endMs());
        assertNull(WordTiming.active(line,799));assertEquals("мир",line.text().substring(WordTiming.active(line,1700).start()));
        assertNull(WordTiming.active(line,2001));
    }
    @Test void multiTimestampEnhancedLinesShiftTheirWordsWithTheRepeat() {
        var lines=LrcParser.parse("[00:01][00:06]<00:01>Hello <00:02>world<00:03>");
        assertEquals(6000,lines.get(1).words().getFirst().startMs());assertEquals(8000,lines.get(1).words().getLast().endMs());
    }
    @Test void krcAndYrcRepresentTheSameAbsoluteTimeline() {
        var relative=WordTiming.provider("[1000,2000]<0,600,0>Тихо <800,900,0>играет",true);
        var absolute=WordTiming.provider("[1000,2000](1000,600,0)Тихо (1800,900,0)играет",false);
        assertEquals(relative,absolute);assertEquals(2,relative.getFirst().words().size());
        assertNull(WordTiming.active(relative.getFirst(),1700));
    }
    @Test void malformedWordOrderFallsBackToUntimedText() {
        var bad=LrcParser.parse("[00:01]<00:02>Bad <00:01>order");
        assertFalse(bad.getFirst().wordTimed());
        assertTrue(WordTiming.provider("[1000,2000]<2000,2000,0>Outside",true).isEmpty());
    }
    @Test void wordRevealUsesSourceTimesAndPlainLrcAppearsTogether() {
        var timed=LrcParser.parse("[00:01]<00:01>One <00:02.800>two<00:03>").getFirst();
        var cues=WorldLyricWords.cues(timed,4000,true);assertEquals(2800,cues.get(1).reveal());
        var plain=WorldLyricWords.cues(new LyricLine(1000,"one two three"),5000,true);
        assertTrue(plain.stream().allMatch(w->w.reveal()==1000));
    }
    @Test void compressedKrcRoundTripAndCorruptionAreBounded() {
        byte[] key={64,71,97,119,94,50,116,71,81,54,49,45,(byte)206,(byte)210,110,105};
        byte[] raw="[1000,2000]<0,600,0>Hello <800,900,0>world".getBytes(StandardCharsets.UTF_8);
        var zip=new Deflater();zip.setInput(raw);zip.finish();byte[] data=new byte[2048];int length=zip.deflate(data);zip.end();
        byte[] krc=new byte[length+4];System.arraycopy("krc1".getBytes(StandardCharsets.US_ASCII),0,krc,0,4);
        for(int i=0;i<length;i++)krc[i+4]=(byte)(data[i]^key[i%16]);
        assertEquals("Hello world",WordTiming.decodeKrc(krc).getFirst().text());
        krc[4]^=127;assertTrue(WordTiming.decodeKrc(krc).isEmpty());
        assertTrue(WordTiming.decodeKrc(new byte[2]).isEmpty());
    }
}
