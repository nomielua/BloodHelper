package ru.bloodhelper.client.config;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.modules.DroppedItemFilter;
import static org.junit.jupiter.api.Assertions.*;
class NextUpdateSettingsTest {
 @Test void droppedItemsAreExactByPotionAndWildcardsAreExplicit(){
  var s=new DroppedItemFilterSettings();s.enabled=true;
  s.selected.add(new DroppedItemFilterSettings.Entry("minecraft:splash_potion","minecraft:strength"));
  s.selected.add(new DroppedItemFilterSettings.Entry("minecraft:ender_pearl",""));s.sanitize();
  var r=DroppedItemFilter.compile(true,s);
  assertTrue(r.hides("minecraft:splash_potion","minecraft:strength"));
  assertFalse(r.hides("minecraft:splash_potion","minecraft:swiftness"));assertFalse(r.hides("minecraft:potion","minecraft:strength"));
  assertTrue(r.hides("minecraft:ender_pearl",null));assertFalse(DroppedItemFilter.compile(false,s).hides("minecraft:ender_pearl",null));
  s.selected.add(new DroppedItemFilterSettings.Entry("minecraft:splash_potion",""));
  assertTrue(DroppedItemFilter.compile(true,s).hides("minecraft:splash_potion","minecraft:fire_resistance"));
 }
 @Test void malformedIdsAndDuplicatesCannotInflateSelection(){
  var s=new DroppedItemFilterSettings();s.selected.add(null);s.selected.add(new DroppedItemFilterSettings.Entry("../bad",""));
  for(int i=0;i<5;i++)s.selected.add(new DroppedItemFilterSettings.Entry("minecraft:splash_potion","minecraft:strength"));
  s.sanitize();assertEquals(1,s.selected.size());assertEquals(1,new Gson().fromJson(new Gson().toJson(s),DroppedItemFilterSettings.class).selected.size());
 }
 @Test void legacyVoiceSettingsAreIgnoredWithoutResettingOtherPreferences() {
  String old="{\"voice\":{\"enabled\":true,\"preferred\":\"PLASMO\",\"servers\":{\"a.example.com\":\"SIMPLE\"}},\"accent\":-12345,\"music\":{\"enabled\":true}}";
  var config=new Gson().fromJson(old,ClientConfig.class);config.sanitize();
  assertEquals(-12345,config.accent);assertTrue(config.music.enabled);
  assertFalse(new Gson().toJson(config).contains("\"voice\""));
 }
 @Test void independentHudPartsAndTitleChoicesSurviveSharingWithoutEnablingModules() throws Exception {
  var c=new ClientConfig();c.performance.layout=c.watermark.layout="SEPARATE";
  c.performance.partPosition("fps").x=.17;c.performance.partPosition("ping").x=.73;
  c.watermark.partPosition("clock").y=.77;c.watermark.partPosition("coordinates").y=.23;
  c.setHudTitle("performance",false);c.setHudTitle("generalHud.fps",false);
  var d=AppearancePreset.decode(AppearancePreset.capture(c).encode()).preview(new ClientConfig());
  assertEquals(.17,d.performance.partPosition("fps").x);assertEquals(.73,d.performance.partPosition("ping").x);
  assertEquals(.77,d.watermark.partPosition("clock").y);assertEquals(.23,d.watermark.partPosition("coordinates").y);
  assertFalse(d.hudTitle("performance"));assertFalse(d.hudTitle("generalHud.fps"));assertTrue(d.hudTitle("generalHud.ram"));
  assertFalse(d.watermark.enabled);
 }
}
