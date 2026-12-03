package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VolumeDragTest {
    @Test void aFastDragCoalescesToTwentyWritesPerSecondButReleaseSendsTheFinalPoint() {
        var drag = new VolumeDrag();
        drag.begin("player-a", 0);
        int requests = 0;
        for (int ms = 0; ms < 1000; ms++) {
            drag.move(ms / 1000.0);
            if (Double.isFinite(drag.request(ms * 1_000_000L, false))) requests++;
        }
        assertEquals(20, requests);
        assertEquals(.999, drag.request(999_000_000L, true));
        assertTrue(Double.isNaN(drag.request(999_000_000L, true)), "No duplicate final write");
    }

    @Test void aDifferentPlayerOrClosedChatDropsPendingWritesInsteadOfRetargetingThem() {
        var drag = new VolumeDrag();
        drag.begin("player-a", .4);
        assertEquals(.4, drag.request(1_000_000L, false));
        drag.move(.9);
        assertFalse(drag.retain("player-b"));
        assertFalse(drag.active());
        assertTrue(Double.isNaN(drag.request(100_000_000L, true)));
        drag.begin("player-b", .2);
        drag.cancel();
        assertTrue(Double.isNaN(drag.request(100_000_000L, true)));
    }

    @Test void merelyOpeningTheControlAndUnchangedDraggedPositionsIssueNoWrites() {
        var drag = new VolumeDrag();
        assertTrue(Double.isNaN(drag.request(1_000_000L, false)));
        drag.begin("player-a", .5);
        assertEquals(.5, drag.request(1_000_000L, false));
        assertTrue(drag.retain("player-a"));
        assertTrue(Double.isNaN(drag.request(2_000_000_000L, false)));
    }

    @Test void draggingBeyondEitherEndClampsVolumeWithoutOverflow() {
        assertEquals(0, VolumeDrag.at(-20, 100, 200));
        assertEquals(.5, VolumeDrag.at(200, 100, 200));
        assertEquals(1, VolumeDrag.at(800, 100, 200));
        assertEquals(0, VolumeDrag.at(Double.NaN, 100, 200));
    }
}
