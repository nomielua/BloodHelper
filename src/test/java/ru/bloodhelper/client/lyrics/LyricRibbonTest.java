package ru.bloodhelper.client.lyrics;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class LyricRibbonTest {
    private final List<LyricLine> lines = LrcParser.parse("[00:01]One\n[00:02]Two\n[00:03]Three\n[00:04]Four");
    private static final long N = 10_000_000_000L;
    private static LyricRibbon.Row row(LyricRibbon.Frame frame, String text) {
        return frame.rows().stream().filter(r -> r.line().text().equals(text)).findFirst().orElseThrow();
    }
    @Test void currentIsCenteredWithRecedingPreviousAndRedUpcoming() {
        var frame = new LyricRibbon().update("song", lines, 2500, 3, N, true);
        assertEquals(0, row(frame, "Two").y());
        assertEquals(1, row(frame, "Two").scaleY());
        assertEquals(-17, row(frame, "One").y(), 1e-8);
        assertEquals(17, row(frame, "Three").y(), 1e-8);
        assertTrue(row(frame, "One").scaleY() < 1);
        assertTrue(row(frame, "Three").scaleY() < 1);
        assertEquals(1, row(frame, "Three").upcoming());
        assertEquals(0, row(frame, "Two").upcoming());
        assertEquals("Two", frame.rows().getLast().line().text());
    }
    @Test void adjacentCueRollsContinuouslyAndSettlesWithin360Milliseconds() {
        var motion = new LyricRibbon();
        var before = motion.update("song", lines, 1990, 3, N, true);
        var start = motion.update("song", lines, 2000, 3, N + 10_000_000, true);
        assertEquals(row(before, "One").y(), row(start, "One").y());
        assertEquals(row(before, "Two").y(), row(start, "Two").y());
        var mid = motion.update("song", lines, 2180, 3, N + 190_000_000, true);
        assertTrue(row(mid, "One").y() < 0);
        assertTrue(row(mid, "Two").y() > 0 && row(mid, "Two").y() < 17);
        assertTrue(row(mid, "Two").scaleY() > row(start, "Two").scaleY());
        var end = motion.update("song", lines, 2360, 3, N + 370_000_000, true);
        assertEquals(0, row(end, "Two").y());
        assertEquals(-17, row(end, "One").y(), 1e-8);
    }
    @Test void repeatedWordsAreDifferentCuesAndStillRoll() {
        var cues = LrcParser.parse("[00:01]Again\n[00:02]Again\n[00:03]Again");
        var motion = new LyricRibbon();
        motion.update("song", cues, 1990, 3, N, true);
        var frame = motion.update("song", cues, 2000, 3, N + 10_000_000, true);
        assertTrue(frame.rows().stream().filter(LyricRibbon.Row::active).findFirst().orElseThrow().y() > 0);
    }
    @Test void seekTrackChangeAndDisabledAnimationSnapToTrueCue() {
        var motion = new LyricRibbon();
        motion.update("song", lines, 1500, 3, N, true);
        assertEquals(0, row(motion.update("song", lines, 2500, 3, N + 10_000_000, true), "Two").y());
        assertEquals(0, row(motion.update("other", lines, 3500, 3, N + 20_000_000, true), "Three").y());
        assertEquals(0, row(motion.update("other", lines, 4000, 3, N + 520_000_000, false), "Four").y());
        assertEquals(0, row(motion.update("other", lines, 1500, 3, N + 530_000_000, true), "One").y());
    }
    @Test void gapsAndBoundariesNeverRepeatOrBorrowStaleWords() {
        var cues = LrcParser.parse("[00:01]One\n[00:02]\n[00:03]Three");
        var motion = new LyricRibbon();
        assertTrue(motion.update("song", cues, 999, 3, N, true).rows().isEmpty());
        assertEquals(1, motion.update("song", cues, 1000, 3, N + 1_000_000, true).rows().size());
        assertTrue(motion.update("song", cues, 2000, 3, N + 1_001_000_000, true).rows().isEmpty());
        assertEquals(1, motion.update("song", cues, 3000, 3, N + 2_001_000_000, true).rows().size());
    }
    @Test void lineCountIsRespectedAndCurrentHasTheSameStableSlot() {
        for (int count = 1; count <= 3; count++) {
            var frame = new LyricRibbon().update("song", lines, 2500, count, N, false);
            assertEquals(count, frame.rows().size());
            assertEquals(0, row(frame, "Two").y());
            assertEquals(20 + (count - 1) * 17, frame.height());
        }
    }
}
