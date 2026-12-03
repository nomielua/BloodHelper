package ru.bloodhelper.client.lyrics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LyricTransitionTest {
    @Test void linesCrossfadeWithoutBlankFrameAndSeekClearsThePreviousSong() {
        var transition=new LyricCrossfade();long n=10_000_000_000L;
        transition.update("a","one",1000,n,true);
        var start=transition.update("a","two",1100,n+100_000_000,true);
        assertEquals("one",start.previous());assertEquals(0,start.progress());
        var mid=transition.update("a","two",1210,n+210_000_000,true);
        assertEquals(.5,mid.progress(),.0001);
        assertEquals("",transition.update("a","one",0,n+220_000_000,true).previous());
        assertEquals("",transition.update("b","new",20,n+230_000_000,true).previous());
    }
    @Test void rowEmphasisInterpolatesButReducedMotionIsImmediate() {
        var state=new LyricTransition();long n=10_000_000_000L;
        state.update("a",0,0,n,true);state.update("a",1,100,n+100_000_000,true);
        assertEquals(.5,state.weight(0,n+220_000_000),.0001);assertEquals(.5,state.weight(1,n+220_000_000),.0001);
        state.update("a",2,200,n+230_000_000,false);assertEquals(1,state.weight(2,n+230_000_000));
    }
}
