package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.bloodhelper.client.config.*;
import ru.bloodhelper.client.gui.ReGlassChatContext;
import static org.junit.jupiter.api.Assertions.*;

class KeyLabelsTest {
    @ParameterizedTest @CsvSource({"w,W", "a,A", "s,S", "d,D", "q,Q", "z,Z", "f5,F5", "1,1", "left.shift,L SHIFT"})
    void savedBindingUsesEnglishEvenWhenDisplayNameWouldBeCyrillic(String key,String expected) {
        assertEquals(expected, KeyLabels.label("key.keyboard."+key,"Пробел"));
    }
    @Test void spaceKeepsLocalizedNameAndMouseButtonsStayReadable() {
        assertEquals("Пробел",KeyLabels.label("key.keyboard.space","Пробел"));
        assertEquals("Space",KeyLabels.label("key.keyboard.space","Space"));
        assertEquals("LMB",KeyLabels.label("key.mouse.left","Пробел"));
        assertEquals("RMB",KeyLabels.label("key.mouse.right","Пробел"));
        assertEquals("[",KeyLabels.label("key.keyboard.left.bracket","Пробел"));
    }
    @Test void oldConfigsKeepKeycapsAndImportedStylesAreBounded() {
        var s=new GeneralHudSettings();assertEquals("KEYCAPS",s.keysStyle);
        s.keysStyle=null;s.sanitize();assertEquals("KEYCAPS",s.keysStyle);
        s.keysStyle="LETTERS";s.sanitize();assertEquals("LETTERS",s.keysStyle);
    }
    @Test void bothNewAppearanceChoicesRoundTripWithoutCopyingStaffData() throws Exception {
        var c=new ClientConfig();c.reglassChatMessages=false;c.generalHud.keysStyle="LETTERS";
        var next=AppearancePreset.decode(AppearancePreset.capture(c).encode()).preview(new ClientConfig());
        assertFalse(next.reglassChatMessages);assertEquals("LETTERS",next.generalHud.keysStyle);
    }
    @Test void chatScopeUnwindsAfterFailureAndSupportsNestedRendering() {
        assertFalse(ReGlassChatContext.drawing());
        try {
            ReGlassChatContext.enter();ReGlassChatContext.enter();ReGlassChatContext.exit();
            assertTrue(ReGlassChatContext.drawing());throw new IllegalStateException("native render failed");
        } catch (IllegalStateException expected) { }
        finally { ReGlassChatContext.exit(); }
        assertFalse(ReGlassChatContext.drawing());
    }
}
