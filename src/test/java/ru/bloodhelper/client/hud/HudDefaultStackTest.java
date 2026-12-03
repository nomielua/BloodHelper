package ru.bloodhelper.client.hud;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;

class HudDefaultStackTest {
    private static ClientConfig config() {
        var c = new ClientConfig(); c.music.enabled = c.watermark.enabled = true; return c;
    }
    @Test void measuredGroupedAndWrappedWatermarksStayAboveMusicAtViewportAndScaleExtremes() {
        for (int[] viewport : new int[][]{{320,180},{320,240},{480,270},{640,360},{960,540},{1920,1080}})
            for (double scale : new double[]{.35,.65,1,2}) for (int watermarkHeight : new int[]{26,34,64,94}) {
                var c = config(); c.music.position.scale = c.watermark.position.scale = scale;
                var watermark = HudLayout.place(viewport[0],viewport[1],440,watermarkHeight,scale,.5,.02,"CENTER",false);
                var target = HudLayout.place(viewport[0],viewport[1],214,119,scale,.5,.035,"CENTER",false);
                var placed = HudDefaultStack.music(c,false,target,watermark.y()+watermark.height(),viewport[1]);
                assertTrue(placed.y() >= watermark.y()+watermark.height()+HudDefaultStack.GAP);
                assertTrue(placed.x() >= 0 && placed.x()+placed.width() <= viewport[0]);
                assertTrue(placed.y()+placed.height() <= viewport[1]);
                assertEquals(.035,c.music.position.y); assertEquals(scale,c.music.position.scale);
                assertEquals(.02,c.watermark.position.y); assertEquals(scale,c.watermark.position.scale);
            }
    }
    @Test void explicitAnchorsAlignmentAndDisabledModulesKeepTheirExactPlacement() {
        var target = new HudLayout.Placement(193,14,139,49,.65);
        for (int variation = 0; variation < 9; variation++) {
            var c = config();
            switch (variation) {
                case 0 -> c.music.position.x = .5000001;
                case 1 -> c.music.position.y = .0350001;
                case 2 -> c.watermark.position.x = .5000001;
                case 3 -> c.watermark.position.y = .0200001;
                case 4 -> c.watermark.alignment = "LEFT";
                case 5 -> c.watermark.bottom = true;
                case 6 -> c.music.enabled = false;
                case 7 -> c.watermark.enabled = false;
                default -> { }
            }
            assertSame(target,HudDefaultStack.music(c,variation==8,target,50,400));
        }
        assertSame(target,HudDefaultStack.music(config(),false,target,-1,400));
    }
    @Test void alreadySeparatedDefaultsAndNormalScaleRemainUnchanged() {
        var target = new HudLayout.Placement(200,40,139,49,.65);
        assertEquals(target,HudDefaultStack.music(config(),false,target,20,400));
        var placed = HudDefaultStack.music(config(),false,target,50,400);
        assertEquals(54,placed.y()); assertEquals(target.x(),placed.x());
        assertEquals(target.width(),placed.width()); assertEquals(target.height(),placed.height());
        assertEquals(target.scale(),placed.scale());
    }
    @Test void exceptionallyTallMusicFitsWithoutChangingItsStoredScale() {
        var c=config(); double stored=c.music.position.scale;
        var placed=HudDefaultStack.music(c,false,new HudLayout.Placement(80,4,160,180,1),55,160);
        assertEquals(59,placed.y()); assertEquals(101,placed.height());
        assertTrue(placed.width()<160); assertEquals(160,placed.x()+placed.width()/2,1);
        assertEquals(stored,c.music.position.scale);
    }
    private static ClientConfig customMusicConfig() {
        var c = config();
        c.music.position.x = .5046875;
        c.music.position.y = .019801980198019802;
        c.music.position.scale = .6676460133528825;
        return c;
    }
    @Test void migratedDefaultWatermarkYieldsToTheCurrentUserMusicPositionWithoutSavingMovement() {
        for (int[] viewport : new int[][]{{320,180},{640,400},{960,540},{1920,1080}})
            for (int watermarkHeight : new int[]{34,64,94}) for (int musicHeight : new int[]{36,75,119,150}) {
                var c = customMusicConfig();
                c.watermark.position.x = .02; c.watermark.alignment = "LEFT";
                c.watermark.sanitize();
                assertEquals(.5,c.watermark.position.x); assertEquals("CENTER",c.watermark.alignment);
                var watermark = HudLayout.place(viewport[0],viewport[1],440,watermarkHeight,c.watermark.position.scale,
                        c.watermark.position.x,c.watermark.position.y,c.watermark.alignment,c.watermark.bottom);
                var music = HudLayout.place(viewport[0],viewport[1],214,musicHeight,c.music.position.scale,
                        c.music.position.x,c.music.position.y,"CENTER",false);
                var placed = HudDefaultStack.watermark(c,false,watermark,music,viewport[1]);
                assertEquals(music.y()+music.height()+HudDefaultStack.GAP,placed.y());
                assertTrue(placed.x() >= 0 && placed.x()+placed.width() <= viewport[0]);
                assertTrue(placed.y()+placed.height() <= viewport[1]);
                assertEquals(.5046875,c.music.position.x); assertEquals(.019801980198019802,c.music.position.y);
                assertEquals(.6676460133528825,c.music.position.scale);
                assertEquals(.5,c.watermark.position.x); assertEquals(.02,c.watermark.position.y);
                assertEquals(ClientConfig.DEFAULT_HUD_SCALE,c.watermark.position.scale);
            }
    }
    @Test void nonIntersectingOrMerelyTouchingMusicDoesNotMoveWatermark() {
        var c = customMusicConfig();
        var watermark = new HudLayout.Placement(200,4,180,20,.65);
        for (var music : new HudLayout.Placement[]{null,
                new HudLayout.Placement(400,4,120,50,.65),
                new HudLayout.Placement(220,100,120,50,.65),
                new HudLayout.Placement(380,4,120,50,.65),
                new HudLayout.Placement(200,24,120,50,.65)})
            assertSame(watermark,HudDefaultStack.watermark(c,false,watermark,music,400));
    }
    @Test void manualWatermarkCombatAndDefaultMusicKeepTheirChosenPlacement() {
        var watermark = new HudLayout.Placement(200,4,180,20,.65);
        var music = new HudLayout.Placement(220,4,120,50,.65);
        for (int variation=0; variation<8; variation++) {
            var c = customMusicConfig();
            switch (variation) {
                case 0 -> c.watermark.position.x = .5000001;
                case 1 -> c.watermark.position.y = .0200001;
                case 2 -> c.watermark.alignment = "LEFT";
                case 3 -> c.watermark.bottom = true;
                case 4 -> c.watermark.enabled = false;
                case 5 -> c.music.enabled = false;
                case 6 -> { c.music.position.x = .5; c.music.position.y = .035; }
                default -> { }
            }
            assertSame(watermark,HudDefaultStack.watermark(c,variation==7,watermark,music,400));
        }
    }
    @Test void customMusicStackFitsTinyViewportAndDoesNotAccumulatePerFrameDisplacement() {
        var c = customMusicConfig();
        var watermark = new HudLayout.Placement(80,3,440,94,1);
        var music = new HudLayout.Placement(230,2,180,149,.65);
        var placed = HudDefaultStack.watermark(c,false,watermark,music,160);
        assertEquals(155,placed.y()); assertEquals(5,placed.height());
        assertTrue(placed.width()<watermark.width()); assertTrue(placed.scale()<watermark.scale());
        assertEquals(300,placed.x()+placed.width()/2,1);
        for (int frame=0;frame<100;frame++) {
            assertEquals(placed,HudDefaultStack.watermark(c,false,watermark,music,160));
            assertSame(placed,HudDefaultStack.watermark(c,false,placed,music,160));
        }
        assertEquals(ClientConfig.DEFAULT_HUD_SCALE,c.watermark.position.scale);
        var noRoom = new HudLayout.Placement(200,0,300,160,.65);
        assertSame(watermark,HudDefaultStack.watermark(c,false,watermark,noRoom,160));
    }

}
