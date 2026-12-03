package ru.bloodhelper.client.gui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThemeColorsTest {
    @Test void allColourRolesPreserveEveryInputAlphaIncludingFullyTransparent() {
        for (int opacity : new int[]{0, 1, 63, 128, 254, 255}) {
            int original = opacity << 24 | 0x819AA4;
            for (int accent : new int[]{0, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF}) {
                assertEquals(opacity, ThemeColors.text(original, accent) >>> 24);
                assertEquals(opacity, ThemeColors.icon(original, accent) >>> 24);
                assertEquals(opacity, ThemeColors.surface(original, accent) >>> 24);
            }
        }
    }
    @Test void TextStaysReadableForDarkLightAndSaturatedSelections() {
        for (int accent : new int[]{0, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0xAC009E}) {
            int surface = ThemeColors.surface(0xFF25272C, accent);
            for (int role : new int[]{0xFFF1F1F3, 0xFFB6B7BF, 0xFF898B96}) {
                int text = ThemeColors.text(role, accent);
                assertTrue(contrast(text, surface) >= 4.5, () -> ThemeColors.hex(accent) + " " + ThemeColors.hex(text));
            }
            assertNotEquals(ThemeColors.text(0xFFF1F1F3, accent), ThemeColors.text(0xFF898B96, accent));
        }
    }
    @Test void hsvPlaneHasWhiteBlackAndSelectedHueCornersAndRoundTripsRgb() {
        assertEquals(0xFFFFFFFF, ThemeColors.hsv(.7, 0, 1));
        assertEquals(0xFF000000, ThemeColors.hsv(.7, 1, 0));
        assertEquals(0xFFFF0000, ThemeColors.hsv(0, 1, 1));
        assertEquals(0xFF00FF00, ThemeColors.hsv(1./3, 1, 1));
        assertEquals(0xFF0000FF, ThemeColors.hsv(2./3, 1, 1));
        for (int rgb : new int[]{0xFF000000, 0xFFFFFFFF, 0xFFCC171D, 0xFF243FAA, 0xFF919191}) {
            float[] hsv = ThemeColors.hsv(rgb);
            assertEquals(rgb, ThemeColors.hsv(hsv[0], hsv[1], hsv[2]));
        }
        assertEquals(0xFFFF0000, ThemeColors.hsv(1, 1, 1));
        assertEquals(0xFF000000, ThemeColors.hsv(Double.NaN, Double.NaN, Double.NaN));
    }
    @Test void ordinaryTextIsNeutralAndExplicitColoursKeepTheirMeaning() {
        int text=ThemeColors.text(0xFFF1F1F3,0xFFCC171D);
        assertTrue(Math.abs(((text>>>16)&255)-((text>>>8)&255))<15);
        int redText=ThemeColors.text(0xFFFF5555,0xFF00FF00);
        assertTrue(((redText>>>16)&255)-((redText>>>8)&255)>80);
        assertEquals(0x00FF00, ThemeColors.timestamp(0xFF00FF00));
        for(int accent:new int[]{0,0x0000FF,0xCC171D})
            assertTrue(contrast(ThemeColors.timestamp(accent),0x151515)>=4.5);
    }
    @Test void lightThemeHasDarkReadableLabelsAcrossAccentColoursAndPreservesAlpha() {
        for (int accent:new int[]{0,0xFFFFFF,0xFFCC171D,0x0000FF,0xFFFF00}) {
            int surface=ThemeColors.surface(0xFF25272C,accent,true);
            assertTrue(luminance(surface)>.65);
            for(int role:new int[]{0xFFF1F1F3,0xFFB6B7BF,0xFF898B96,0xFFCC171D,0xFF55FF55}) {
                int text=ThemeColors.text(role,accent,true);
                assertTrue(contrast(text,surface)>=4.5);
                assertTrue(contrast(ThemeColors.icon(role,accent,true),surface)>=3);
                assertEquals(0x71,ThemeColors.text((role&0xFFFFFF)|0x71000000,accent,true)>>>24);
                assertEquals(0x71,ThemeColors.surface((role&0xFFFFFF)|0x71000000,accent,true)>>>24);
            }
        }
    }
    @Test void hexEditorOnlyCommitsCompleteRgbColours() {
        assertEquals(0xFF0123AB, ThemeColors.parseHex("#0123ab").orElseThrow());
        assertEquals(0xFF0123AB, ThemeColors.parseHex("0123AB").orElseThrow());
        assertEquals("#0123AB", ThemeColors.hex(0x120123AB));
        for (String unfinished : new String[]{"", "#", "12345", "#1234567", "FFGG00", " #123456", "#fff"})
            assertTrue(ThemeColors.parseHex(unfinished).isEmpty(), unfinished);
        assertTrue(ThemeColors.parseHex(null).isEmpty());
    }
    private static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);
    }
    private static double luminance(int c) { return .2126*linear((c>>>16)&255)+.7152*linear((c>>>8)&255)+.0722*linear(c&255); }
    private static double linear(int c) { double n=c/255.; return n<=.04045?n/12.92:Math.pow((n+.055)/1.055,2.4); }
}
