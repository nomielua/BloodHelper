package ru.bloodhelper.client.hud;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class HudLayoutTest {
    @Test void musicButtonsRemainDisjointAtUserScaleAndSmallGuiViewports() {
        for (int[] viewport : new int[][]{{320,200},{426,266},{640,400},{960,540},{1920,1080}})
            for (double scale : new double[]{.35,.65,.6676460133528825,1,1.5,2}) {
                var box = HudLayout.place(viewport[0],viewport[1],214,75,scale,.5046875,.019801980198019802,"CENTER",false);
                var heart = HudLayout.clip(box,180,3,24,16);
                var speaker = HudLayout.clip(box,180,20,24,15);
                var progress = HudLayout.clip(box,14,36,186,10);
                assertNotNull(heart); assertNotNull(speaker); assertNotNull(progress);
                assertTrue(heart.y()+heart.height() <= speaker.y(), "Heart overlaps speaker at "+box.scale());
                assertTrue(speaker.y()+speaker.height() <= progress.y(), "Speaker overlaps progress at "+box.scale());
                for (var hit : new HudLayout.Placement[]{heart,speaker,progress}) {
                    assertTrue(hit.x()>=box.x() && hit.y()>=box.y());
                    assertTrue(hit.x()+hit.width()<=box.x()+box.width() && hit.y()+hit.height()<=box.y()+box.height());
                }
            }
    }
    @Test void sharedBoundariesClipWithoutInventingHitsOutsideTheWidget() {
        for (double scale : new double[]{.15,.35,.444,.6676460133528825,1,1.75}) {
            var box = new HudLayout.Placement(100,20,(int)Math.ceil(214*scale),(int)Math.ceil(75*scale),scale);
            for(int boundary=4;boundary<210;boundary++) {
                var left=HudLayout.clip(box,0,0,boundary,75);
                var right=HudLayout.clip(box,boundary,0,214-boundary,75);
                assertNotNull(left);assertNotNull(right);
                assertEquals(left.x()+left.width(),right.x());
            }
            assertNull(HudLayout.clip(box,-20,-20,10,10));
            assertNull(HudLayout.clip(box,230,100,10,10));
            var clipped=HudLayout.clip(box,-10,-10,30,30);
            assertEquals(box.x(),clipped.x());assertEquals(box.y(),clipped.y());
        }
    }
    @Test void defaultLayoutKeepsItsProportionsAtLargeMinecraftGuiScales() {
        var music = HudLayout.place(480,270,214,94,1,.5,.035,"CENTER",false);
        var performance = HudLayout.place(480,270,118,101,1,.02,.035,"LEFT",false);
        var cooldown = HudLayout.place(480,270,160,67,1,.02,.35,"LEFT",false);
        var armor = HudLayout.place(480,270,160,66,1,.02,.63,"LEFT",false);
        var items = HudLayout.place(480,270,181,63,1,.5,.12,"CENTER",true);
        var notifications = HudLayout.place(480,270,214,137,1,.98,.78,"RIGHT",false);
        assertTrue(performance.x()+performance.width()<music.x());
        assertTrue(cooldown.y()+cooldown.height()<armor.y());
        assertTrue(items.x()+items.width()<notifications.x());
        assertEquals(.675,music.scale(),.0001);
        assertEquals(1,HudLayout.scale(640,400,214,94,1));
    }
    @Test void extremeUserPositionsAndScalesStillFitInsideViewport() {
        for(int width:new int[]{320,480,640})for(int height:new int[]{240,270,400}) {
            var p=HudLayout.place(width,height,214,200,2,2,-1,"RIGHT",true);
            assertTrue(p.x()>=0&&p.y()>=0&&p.x()+p.width()<=width&&p.y()+p.height()<=height);
        }
    }
}
