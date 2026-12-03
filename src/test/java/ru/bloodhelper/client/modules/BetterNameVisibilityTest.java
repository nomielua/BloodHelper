package ru.bloodhelper.client.modules;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BetterNameVisibilityTest {
    @Test void repeatedPassesDoNotAccumulateScaleOrMoveTheTopAnchor() {
        var original = new Matrix4f().translate(3,4,30).scale(.025f,-.025f,.025f);
        var saved = new Matrix4f(original);
        var first = BetterNameVisibilityModule.scalePose(original,.2);
        var second = BetterNameVisibilityModule.scalePose(original,.2);
        assertEquals(saved,original); assertEquals(first,second);
        var anchor = new Vector4f(0,9,0,1);
        assertTrue(anchor.mul(first,new Vector4f()).equals(anchor.mul(original,new Vector4f()),.0001f));
    }
    @Test void clearingTeamColorsNeverChangesTheSharedNameAndKeepsOtherStyles() {
        var nested = Component.literal("two").withStyle(Style.EMPTY.withColor(0x123456).withItalic(true));
        var original = Component.literal("one").withStyle(Style.EMPTY.withColor(0xFF0000).withBold(true))
                .append(Component.empty().append(nested));
        var copy = BetterNameVisibilityModule.withoutTeamColors(original);
        assertEquals("onetwo",copy.getString());
        assertNotNull(original.getStyle().getColor()); assertNotNull(nested.getStyle().getColor());
        copy.visit((style,text) -> {
            if (text.isEmpty()) return java.util.Optional.empty();
            assertNull(style.getColor()); assertTrue(style.isBold());
            if (text.equals("two")) assertTrue(style.isItalic());
            return java.util.Optional.empty();
        },Style.EMPTY);
    }
    @Test void formattedNameFilterKeepsCharactersAndNonColorStyle() {
        var style = Style.EMPTY.withColor(0x123456).withBold(true);
        net.minecraft.util.FormattedCharSequence original = sink -> sink.accept(0,style,0x1F600) && sink.accept(2,style,'Ж');
        StringBuilder text = new StringBuilder();
        assertTrue(BetterNameVisibilityModule.withoutTeamColors(original).accept((index,s,point) -> {
            assertNull(s.getColor()); assertTrue(s.isBold()); text.appendCodePoint(point); return true;
        }));
        assertEquals("😀Ж",text.toString()); assertNotNull(style.getColor());
    }
}
