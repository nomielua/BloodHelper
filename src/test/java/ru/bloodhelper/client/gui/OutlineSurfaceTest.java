package ru.bloodhelper.client.gui;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;

class OutlineSurfaceTest {
    @Test void zeroOpacityRemovesBothShapesAndFadeIsMonotonicWithoutChangingHue() {
        for (boolean light : new boolean[]{false,true}) for (boolean menu : new boolean[]{false,true}) {
            int previousFill = -1, previousRim = -1;
            var opaque = OutlineSurface.colors(255, 0xFFCC171D, light, menu);
            for (int opacity = 0; opacity <= 255; opacity++) {
                var colors = OutlineSurface.colors(opacity, 0xFFCC171D, light, menu);
                int fill = colors.fill() >>> 24, rim = colors.rim() >>> 24;
                assertTrue(fill >= previousFill && rim >= previousRim);
                assertTrue(fill <= opacity && rim <= opacity);
                assertEquals(opaque.fill() & 0xFFFFFF, colors.fill() & 0xFFFFFF);
                assertEquals(opaque.rim() & 0xFFFFFF, colors.rim() & 0xFFFFFF);
                if (opacity == 0) { assertEquals(0,fill); assertEquals(0,rim); }
                previousFill = fill; previousRim = rim;
            }
            assertTrue((opaque.rim() >>> 24) > (opaque.fill() >>> 24));
        }
    }
    @Test void neutralFillAndReadableAccentSurviveDarkLightAndExtremeCustomColors() {
        for (boolean light : new boolean[]{false,true}) {
            int neutral = OutlineSurface.colors(255,0xFFCC171D,light,false).fill();
            for (int accent : new int[]{0xFF000000,0xFFFFFFFF,0xFFCC171D,0xFF0000FF,0xFFFFFF00,0xFF00FF00}) {
                var colors = OutlineSurface.colors(255,accent,light,false);
                assertEquals(neutral,colors.fill(), "Fill must not be tinted by the accent");
                assertTrue(contrast(colors.rim(), colors.fill()) >= 2.7, "Accent edge lost contrast");
                int text = ThemeColors.text(0xFFF1F1F3,accent,light);
                assertTrue(contrast(text,colors.fill()) >= 4.5, "Text role does not match the surface theme");
            }
            assertTrue(light ? luminance(neutral) > .8 : luminance(neutral) < .03);
        }
    }
    @Test void menuUsesAStrongerReadingSurfaceWhileHudStaysLighterThanMatte() {
        for (boolean light : new boolean[]{false,true}) {
            var hud = OutlineSurface.colors(210,0xFFCC171D,light,false);
            var menu = OutlineSurface.colors(210,0xFFCC171D,light,true);
            assertTrue((hud.fill() >>> 24) < (menu.fill() >>> 24));
            assertTrue((menu.fill() >>> 24) < 210);
            assertEquals(hud.rim(),menu.rim());
            assertEquals(0,OutlineSurface.colors(-3,0,light,false).fill() >>> 24);
            assertEquals(255,OutlineSurface.colors(500,0,light,false).rim() >>> 24);
        }
    }
    @Test void outlineRoundTripsWithoutChangingExistingStylesDefaultsOrAnchors() {
        var gson = new Gson();
        for (String style : new String[]{"LIQUID_GLASS","MATTE","OUTLINE"}) {
            var c = new ClientConfig(); c.surfaceStyle = style;
            c.music.position.x = .73; c.music.position.y = .29; c.music.position.scale = 1.2;
            var loaded = gson.fromJson(gson.toJson(c),ClientConfig.class); loaded.sanitize();
            assertEquals(style,loaded.surfaceStyle);
            assertEquals(.73,loaded.music.position.x); assertEquals(.29,loaded.music.position.y);
            assertEquals(1.2,loaded.music.position.scale);
        }
        assertEquals("LIQUID_GLASS",new ClientConfig().surfaceStyle);
        for (String invalid : new String[]{null,"GLASS","unknown"}) {
            var c = new ClientConfig(); c.surfaceStyle=invalid; c.sanitize(); assertEquals("LIQUID_GLASS",c.surfaceStyle);
        }
    }
    private static double contrast(int first, int second) {
        double a=luminance(first),b=luminance(second);return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);
    }
    private static double luminance(int rgb) {
        return .2126*linear((rgb>>>16)&255)+.7152*linear((rgb>>>8)&255)+.0722*linear(rgb&255);
    }
    private static double linear(int channel) {
        double c=channel/255.;return c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4);
    }
}
