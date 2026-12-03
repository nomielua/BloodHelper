package ru.bloodhelper.client.discord;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PresenceCaptureGateTest {
 @Test void stableMetadataIsCapturedTwicePerSecond(){var g=new PresenceCaptureGate();int captures=0;for(int tick=0;tick<20;tick++)if(g.due(tick*50_000_000L,0,"1"))captures++;assertEquals(2,captures);}
 @Test void privacyConfigConnectionAndUidDoNotWaitForTimer(){var g=new PresenceCaptureGate();assertTrue(g.due(0,1,""));assertFalse(g.due(1,1,""));assertTrue(g.due(2,2,""));assertTrue(g.due(3,2,"1"));g.invalidate();assertTrue(g.due(4,2,"1"));}
}
