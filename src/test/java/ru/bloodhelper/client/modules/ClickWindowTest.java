package ru.bloodhelper.client.modules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ClickWindowTest {
    @Test void slidingWindowDropsOnlyOldClicks() { var w=new ClickWindow();w.press(1);w.press(500_000_001);assertEquals(2,w.count(999_999_999));assertEquals(1,w.count(1_000_000_001));w.reset();assertEquals(0,w.count(1_000_000_001)); }
    @Test void inputCannotGrowStorageIndefinitely() {var w=new ClickWindow();for(int i=0;i<10000;i++)w.press(i);assertEquals(256,w.count(10001));}
}
