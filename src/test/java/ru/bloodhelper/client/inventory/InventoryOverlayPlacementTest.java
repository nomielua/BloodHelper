package ru.bloodhelper.client.inventory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class InventoryOverlayPlacementTest {
    @Test void creativeButtonClearsTheEffectFromTheReportedScreenshot() {
        var p=InventoryOverlayPlacement.avoidEffects(274,44,83,18,434,267,74,44,195,136,1);
        assertFalse(overlap(p.x(),p.y(),83,18,269,44,120,33));
        assertTrue(p.x()>=2 && p.x()+83<=432 && p.y()>=2 && p.y()+18<=265);
    }
    @Test void survivalAndCreativePanelsClearTallEffectColumns() {
        for(int bodyWidth:new int[]{176,195})for(int count:new int[]{1,5,12}){
            var p=InventoryOverlayPlacement.avoidEffects(310,40,190,244,640,360,210,40,bodyWidth,166,count);
            assertFalse(overlap(p.x(),p.y(),190,244,210+bodyWidth+2,40,120,count<=5?count*33:164));
        }
    }
    @Test void narrowScreensRespectCompactEffectsAndStayReachable() {
        var p=InventoryOverlayPlacement.avoidEffects(285,40,83,18,380,240,100,40,176,166,8);
        assertFalse(overlap(p.x(),p.y(),83,18,278,40,32,164));
        assertTrue(p.x()>=2 && p.x()+83<=378 && p.y()>=2 && p.y()+18<=238);
    }
    @Test void customPositionsAndNoEffectDefaultsArePreserved() {
        assertEquals(new InventoryOverlayPlacement.Point(12,20),InventoryOverlayPlacement.avoidEffects(12,20,83,18,640,360,210,40,176,166,5));
        assertEquals(new InventoryOverlayPlacement.Point(391,40),InventoryOverlayPlacement.avoidEffects(391,40,83,18,640,360,210,40,176,166,0));
    }
    private static boolean overlap(int x,int y,int w,int h,int a,int b,int c,int d){return x<a+c&&x+w>a&&y<b+d&&y+h>b;}
}
