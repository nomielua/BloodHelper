package ru.bloodhelper.client.gui;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class ReGlassGuiRulesTest {
 @Test void customServerGuiGlyphsAreRecognizedWithoutBlockingOrdinaryLabels(){
  assertTrue(ReGlassGuiRules.hasGuiGlyph("\uE102Идеи"));
  assertTrue(ReGlassGuiRules.hasGuiGlyph(new String(Character.toChars(0xF0002))));
  assertFalse(ReGlassGuiRules.hasGuiGlyph("Инвентарь · 宝箱 · Ideas"));
  assertFalse(ReGlassGuiRules.hasGuiGlyph("Heart ♥ ✔"));
 }
 @Test void replacesBackgroundsAcrossMenusContainersAndHud(){
  for(String p:new String[]{"widget/button","widget/button_disabled","widget/slider_handle_highlighted","widget/text_field","hud/hotbar","hud/hotbar_offhand_left","tooltip/background","container/inventory/effect_background_large","container/creative_inventory/tab_top_selected_1","recipe_book/tab_selected"})assertTrue(ReGlassGuiRules.sprite(p),p);
 }
 @Test void preservesItemEffectAndProgressIcons(){
  for(String p:new String[]{"item/shield","mob_effect/strength","hud/heart/full","hud/experience_bar_progress","container/furnace/lit_progress","container/brewing_stand/brew_progress","recipe_book/button"})assertFalse(ReGlassGuiRules.sprite(p),p);
 }
 @Test void selectionAndTooltipBordersAreOutlines(){assertTrue(ReGlassGuiRules.outline("hud/hotbar_selection"));assertTrue(ReGlassGuiRules.outline("tooltip/frame"));assertFalse(ReGlassGuiRules.outline("hud/hotbar"));}
 @Test void onlyLargeContainerTextureSheetsAreReplaced(){
  assertTrue(ReGlassGuiRules.container("textures/gui/container/inventory.png",176,166));
  assertTrue(ReGlassGuiRules.container("textures/gui/container/generic_54.png",176,126));
  assertFalse(ReGlassGuiRules.container("textures/gui/container/furnace.png",24,17));
  assertFalse(ReGlassGuiRules.container("textures/gui/title/minecraft.png",256,64));
 }
 @Test void onlyDarkTranslucentBackgroundsAreReplaced(){
  assertTrue(ReGlassGuiRules.background(160,9,0x80000000));
  for(int c:new int[]{0x00FFFFFF,0x80FFFFFF,0xFF000000,0x8040FF40})assertFalse(ReGlassGuiRules.background(160,9,c));
  assertFalse(ReGlassGuiRules.background(16,16,0x80000000));
 }
}
