package ru.bloodhelper.client.config;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HudEditorSettingsTest {
    @Test void movableChatPanelSurvivesRestartAndStaysOnSmallerScreen(){
        var c=new HudEditorSettings();c.chatPanel.move(405,190,640,360,110,20);
        var gson=new com.google.gson.Gson();var restored=gson.fromJson(gson.toJson(c),HudEditorSettings.class);restored.sanitize();
        assertTrue(restored.chatPanel.moved);assertEquals(405,restored.chatPanel.x(0,640,110));
        assertEquals(190,restored.chatPanel.y(0,360,20));
        assertTrue(restored.chatPanel.x(0,320,110)<=208);assertTrue(restored.chatPanel.y(0,180,20)<=158);
    }
    @Test void oldOrNullConfigGetsAReachableDefaultPanel(){
        var c=new com.google.gson.Gson().fromJson("{\"chatPanel\":null}",HudEditorSettings.class);c.sanitize();
        assertNotNull(c.chatPanel);assertFalse(c.chatPanel.moved);assertEquals(70,c.chatPanel.x(70,640,110));
    }
}
