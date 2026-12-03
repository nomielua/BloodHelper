package ru.bloodhelper.client.gui;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ScrollBarDragTest {
 private ScrollBarDrag bar(){var b=new ScrollBarDrag();b.configure(100,10,3,200,24,0,600);return b;}
 @Test void grabsThumbWithoutJumpAndTracksPointerOutsideTrack(){var b=bar();assertTrue(b.press(98,25));assertEquals(0,b.value(),.001);assertTrue(b.drag(100));assertEquals(300,b.value(),.001);assertTrue(b.drag(999));assertEquals(600,b.value());}
 @Test void trackClickCentersThumbAndClampsEnds(){var b=bar();assertTrue(b.press(101,185));assertEquals(600,b.value());b.drag(-100);assertEquals(0,b.value());}
 @Test void releaseStopsScrolling(){var b=bar();b.press(101,20);assertTrue(b.release());assertFalse(b.drag(99));assertEquals(0,b.value());}
 @Test void hiddenOrNonOverflowingBarsDoNotCapture(){var b=bar();b.hide();assertFalse(b.press(101,20));b.configure(100,10,3,20,24,0,50);assertFalse(b.press(101,15));b.configure(100,10,3,200,24,0,0);assertFalse(b.press(101,20));}
 @Test void outsideTrackDoesNotConsumeContentClick(){var b=bar();assertFalse(b.press(90,30));assertFalse(b.press(101,220));}
 @Test void geometryRefreshRetainsGrabOffset(){var b=bar();b.press(101,25);b.drag(75);b.hide();b.configure(100,10,3,200,24,b.value(),600);assertTrue(b.drag(100));assertEquals(300,b.value(),.001);}
}
