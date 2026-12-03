package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.HudEditorSettings;
import static org.junit.jupiter.api.Assertions.*;

class AdaptiveHudLayoutTest {
    private static HudLayout.Placement place(HudEditorSettings s, String key, ClientConfig.HudPosition p,
                                             String alignment, boolean bottom, int w, int h) {
        var natural = HudLayout.place(w,h,100,30,p.scale,p.x,p.y,alignment,bottom);
        return AdaptiveHudLayout.place(s,key,false,p,alignment,bottom,natural,w,h);
    }
    @Test void optInKeepsOriginalLayoutUntilEnabled() {
        var s = new HudEditorSettings(); var p = new ClientConfig.HudPosition(.9,.2);
        assertEquals(HudLayout.place(800,600,100,30,p.scale,p.x,p.y,"RIGHT",false),place(s,"armor",p,"RIGHT",false,800,600));
        assertTrue(s.edgeAnchors.isEmpty());
    }
    @Test void rightAndBottomMarginsStayFixedAfterResizeAndGuiScaleChange() {
        var s = new HudEditorSettings(); s.adaptive=true; var p=new ClientConfig.HudPosition(.97,.04);
        var a=place(s,"armor",p,"RIGHT",true,1000,700);
        var b=place(s,"armor",p,"RIGHT",true,640,400);
        assertEquals(1000-a.x()-a.width(),640-b.x()-b.width());
        assertEquals(700-a.y()-a.height(),400-b.y()-b.height());
        assertEquals(.97,p.x); assertEquals(.04,p.y);
    }
    @Test void shrinkClampsButRestoreDoesNotForgetChosenMargins() {
        var s = new HudEditorSettings(); s.adaptive=true; var p=new ClientConfig.HudPosition(.3,.3);
        var original=place(s,"armor",p,"LEFT",false,1400,900);
        var small=place(s,"armor",p,"LEFT",false,160,90);
        assertTrue(small.x()>=0 && small.x()+small.width()<=160);
        assertTrue(small.y()>=0 && small.y()+small.height()<=90);
        assertEquals(original,place(s,"armor",p,"LEFT",false,1400,900));
    }
    @Test void centerAnchorFollowsScreenCenterAndManualDragRecapturesMargin() {
        var s = new HudEditorSettings(); s.adaptive=true; var p=new ClientConfig.HudPosition(.5,.04);
        var a=place(s,"music",p,"CENTER",false,800,600);
        var b=place(s,"music",p,"CENTER",false,1200,900);
        assertEquals(a.x()+a.width()/2.0-400,b.x()+b.width()/2.0-600,.5);
        p.x=.12;
        var moved=place(s,"music",p,"CENTER",false,1200,900);
        var resized=place(s,"music",p,"CENTER",false,1000,700);
        assertEquals(moved.x(),resized.x());
    }
    @Test void normalAndCombatLayoutsDoNotShareAnchorsAndMalformedStateIsRemoved() {
        var s = new HudEditorSettings(); s.adaptive=true; var p=new ClientConfig.HudPosition(.1,.1);
        place(s,"armor",p,"LEFT",false,800,600);
        var normal=s.edgeAnchors.get("normal:armor");
        var b=HudLayout.place(800,600,100,30,p.scale,.8,.8,"RIGHT",false);
        AdaptiveHudLayout.place(s,"armor",true,p,"RIGHT",false,b,800,600);
        assertNotSame(normal,s.edgeAnchors.get("combat:armor"));
        normal.offsetX=Double.NaN; s.sanitize();
        assertFalse(s.edgeAnchors.containsKey("normal:armor")); assertTrue(s.edgeAnchors.containsKey("combat:armor"));
    }
}
