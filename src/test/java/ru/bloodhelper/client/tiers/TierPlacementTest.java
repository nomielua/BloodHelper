package ru.bloodhelper.client.tiers;
import java.util.*;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TierPlacementTest {
 @Test void leftAndRightKeepDecoratedServerNameAndIsolateStyles() {
  var click = new ClickEvent.RunCommand("/msg Player ");
  var original = Component.empty().setStyle(Style.EMPTY.withClickEvent(click).withBold(true))
      .append(Component.literal("[VIP] ").withColor(0xAA0000))
      .append(Component.literal("Player").withColor(0x00AAFF))
      .append(Component.literal(" [team]").withColor(0x00FF00));
  var before = original.copy();
  var badge = Component.literal("HT1").withColor(0xFFD55A);
  for (String side : List.of("LEFT", "RIGHT")) {
   var result = TierDisplay.arrange(original, badge, side);
   assertEquals(side.equals("LEFT") ? "HT1 · [VIP] Player [team]" : "[VIP] Player [team] · HT1", result.getString());
   result.visit((style,text)->{
    if (text.equals("Player")) { assertEquals(click,style.getClickEvent()); assertTrue(style.isBold()); assertEquals(0x00AAFF,style.getColor().getValue()); }
    if (text.equals("HT1")) { assertNull(style.getClickEvent()); assertFalse(style.isBold()); assertEquals(0xFFD55A,style.getColor().getValue()); }
    return Optional.empty();
   },Style.EMPTY);
   assertEquals(before,original);
  }
 }
 @Test void oldOrInvalidConfigurationsDefaultToLeftAndRightSurvivesSanitization() {
  var gson=new com.google.gson.Gson();
  for (String json:List.of("{}","{\"position\":null}","{\"position\":\"unknown\"}")) {
   var s=gson.fromJson(json,ru.bloodhelper.client.config.PlayerDisplaySettings.OtherTiers.class);s.sanitize();assertEquals("LEFT",s.position);
  }
  var s=new ru.bloodhelper.client.config.PlayerDisplaySettings.OtherTiers();s.position="RIGHT";s.sanitize();
  assertEquals("RIGHT",gson.fromJson(gson.toJson(s),ru.bloodhelper.client.config.PlayerDisplaySettings.OtherTiers.class).position);
 }
}
