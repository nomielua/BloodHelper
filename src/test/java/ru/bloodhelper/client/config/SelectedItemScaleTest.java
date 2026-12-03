package ru.bloodhelper.client.config;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SelectedItemScaleTest {
    private static LegendarySizeSettings.SelectedItem item(String name,int percent) {
        var e = new LegendarySizeSettings.SelectedItem(new DropGuardSettings.Entry("minecraft:diamond_sword",name,name,"", ""));
        e.percent=percent; return e;
    }
    @Test void selectedVariantsHaveIndependentPercentagesAndOnlyAffectFirstPerson() {
        var s=new LegendarySizeSettings();var first=item("First",50);var second=item("Second",80);
        s.selectedItems.add(first);s.selectedItems.add(second);
        String key="selected:"+first.item.key();assertEquals(1,s.scale(key, true));s.enabled=true;
        assertEquals(.5f,s.scale(key, true));assertEquals(.8f,s.scale("selected:"+second.item.key(), true));
        assertEquals(1,s.scale(key, false));
        assertEquals(1f,s.scale("cloud_sword", true));assertEquals(1,s.scale("cloud_sword", false));
        var restored=new Gson().fromJson(new Gson().toJson(s),LegendarySizeSettings.class);restored.sanitize();
        assertEquals(.5f,restored.scale(key, true));
        restored.selectedItems.clear();assertEquals(1,restored.scale(key, true));
    }
    @Test void corruptedSelectionsAreBoundedDeduplicatedAndCannotHideTheItem() {
        var s=new LegendarySizeSettings();s.selectedItems.add(null);s.selectedItems.add(item("A",-50));s.selectedItems.add(item("A",75));s.selectedItems.add(item("B",999));
        var invalid=item("bad",50);invalid.item.itemId="../../other";s.selectedItems.add(invalid);s.sanitize();
        assertEquals(2,s.selectedItems.size());assertEquals(10,s.selectedItems.get(0).percent);assertEquals(500,s.selectedItems.get(1).percent);
        s.selectedItems=null;s.sanitize();assertTrue(s.selectedItems.isEmpty());
    }
}
