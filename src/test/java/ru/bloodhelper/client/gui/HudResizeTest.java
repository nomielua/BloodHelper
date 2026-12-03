package ru.bloodhelper.client.gui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudResizeTest {
    @Test void cornerKeepsOppositeCornerAndAspectRatio() {
        var r=HudResize.resize(100,80,120,60,.65,2|8,60,30,640,400);
        assertEquals(100,r.x(),1e-6);assertEquals(80,r.y(),1e-6);
        assertEquals(180,r.width(),1e-6);assertEquals(90,r.height(),1e-6);assertEquals(.975,r.scale(),1e-6);
    }
    @Test void leftEdgeKeepsRightEdgeAndVerticalCenter() {
        var r=HudResize.resize(100,80,120,60,.65,1,-60,0,640,400);
        assertEquals(220,r.x()+r.width(),1e-6);assertEquals(110,r.y()+r.height()/2,1e-6);
    }
    @Test void neverInvertsOrExceedsScaleAndScreenBounds() {
        for(double amount:new double[]{-10000,10000}) {
            var r=HudResize.resize(200,100,120,60,.65,2|8,amount,amount,640,400);
            assertTrue(r.scale()>=.35&&r.scale()<=2);
            assertTrue(r.width()>0&&r.height()>0);
            assertTrue(r.x()+r.width()<=640+1e-6&&r.y()+r.height()<=400+1e-6);
            assertEquals(2,r.width()/r.height(),1e-6);
        }
    }
    @Test void repeatedDragIsCalculatedFromPressNotFromLastFrame() {
        var first=HudResize.resize(100,80,120,60,.65,2|8,30,15,640,400);
        var next=HudResize.resize(100,80,120,60,.65,2|8,60,30,640,400);
        assertEquals(.8125,first.scale(),1e-6);assertEquals(.975,next.scale(),1e-6);
    }
}
