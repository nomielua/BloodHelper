package ru.bloodhelper.client.gui;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.HudEditorSettings;
import static org.junit.jupiter.api.Assertions.*;

class HudEditorTest {
    @Test void historyStoresWholeGroupAndRedoIsDiscardedOnlyByANewEdit() {
        var history=new HudEditHistory<Map<String,Integer>>(50);
        var a=Map.of("armor",10,"music",20);var b=Map.of("armor",30,"music",40);var c=Map.of("armor",50,"music",60);
        history.record(a,b);history.record(b,c);
        assertEquals(b,history.undo());assertEquals(a,history.undo());assertNull(history.undo());
        assertEquals(b,history.redo());history.record(b,b);assertTrue(history.canRedo());
        history.record(b,Map.of("armor",31,"music",41));assertFalse(history.canRedo());
    }
    @Test void historyLimitAndExplicitContextResetDoNotRetainOldLayouts() {
        var history=new HudEditHistory<Integer>(2);
        history.record(0,1);history.record(1,2);history.record(2,3);
        assertEquals(2,history.undo());assertEquals(1,history.undo());assertNull(history.undo());
        history.clear();assertFalse(history.canUndo());assertFalse(history.canRedo());
    }
    @Test void settingsKeepCombatAndNormalLocksIndependentAndSanitizeUnknownKeys() {
        var settings=new HudEditorSettings();
        settings.normalLocks=new LinkedHashSet<>(java.util.Arrays.asList("armor.head","music","itemCounter.minecraft:totem_of_undying","not-widget",null));
        settings.combatLocks=new LinkedHashSet<>(List.of("armor"));settings.gap=999;settings.sanitize();
        assertEquals(3,settings.normalLocks.size());assertEquals(32,settings.gap);
        settings.normalLocks.remove("music");assertEquals(java.util.Set.of("armor"),settings.combatLocks);
        settings.normalLocks=null;settings.combatLocks=null;settings.sanitize();assertTrue(settings.normalLocks.isEmpty());assertTrue(settings.combatLocks.isEmpty());
    }
    @Test void groupClampPreservesItsTranslationAndRelativeDistances() {
        var group=new HudSnap.Box(30,40,180,70);
        var result=HudSnap.move(group,1000,-1000,List.of(),640,400,false,8);
        assertEquals(430,result.dx());assertEquals(-40,result.dy());assertTrue(result.guides().isEmpty());
        assertEquals(140,(140+result.dx())-(0+result.dx()));
    }
    @Test void snapToScreenCenterAndEdgesUsesGroupNotIndividualItems() {
        var group=new HudSnap.Box(30,40,100,60);
        var center=HudSnap.move(group,239,128,List.of(),640,400,true,8);
        assertEquals(240,center.dx());assertEquals(130,center.dy());assertEquals(2,center.guides().size());
        var edge=HudSnap.move(group,-29,1,List.of(),640,400,true,8);
        assertEquals(-30,edge.dx());
    }
    @Test void neighboringBlocksSnapToAnEightPixelGap() {
        var group=new HudSnap.Box(30,80,40,30);var neighbor=new HudSnap.Box(100,80,50,30);
        var result=HudSnap.move(group,126,0,List.of(neighbor),640,400,true,8);
        assertEquals(128,result.dx());assertTrue(result.guides().stream().anyMatch(g->g.vertical()&&g.gap()==8));
    }
    @Test void spaceBetweenTwoNeighborsIsEqualized() {
        var group=new HudSnap.Box(0,100,40,30);
        var result=HudSnap.move(group,171,0,List.of(new HudSnap.Box(100,100,40,30),new HudSnap.Box(240,100,40,30)),640,400,true,8);
        assertEquals(170,result.dx());assertTrue(result.guides().stream().anyMatch(g->g.gap()==30));
    }
    @Test void disabledSnappingDoesNotMoveTowardNearbyGuide() {
        var group=new HudSnap.Box(30,40,100,60);
        var result=HudSnap.move(group,239,128,List.of(),640,400,false,8);
        assertEquals(239,result.dx());assertEquals(128,result.dy());assertTrue(result.guides().isEmpty());
    }
}
