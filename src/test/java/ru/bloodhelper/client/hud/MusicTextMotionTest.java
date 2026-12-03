package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import java.awt.Font;
import java.awt.Color;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MusicTextMotionTest {
    @Test void typewriterRevealsWholeUnicodeClustersAndKeepsPunctuation() {
        var reveal = new MusicTextMotion.Reveal();
        String text = "n\u0303🇪🇸👩🏽‍🎤!";
        assertEquals("", reveal.prefix(text, 0));
        assertEquals("n\u0303", reveal.prefix(text, .25));
        assertEquals("n\u0303🇪🇸", reveal.prefix(text, .5));
        assertEquals("n\u0303🇪🇸👩🏽‍🎤", reveal.prefix(text, .75));
        assertEquals(text, reveal.prefix(text, 1));
        assertEquals("", reveal.prefix(text, Double.NaN));
        assertEquals("¡", reveal.prefix("¡Sí!", .25));
        assertEquals("か\u3099", reveal.prefix("か\u3099A", .5));
    }

    @Test void gradientRetainsWholeShapingContextAndClipsAreAdjacentAndBounded() {
        String text = "office ffi — ¡Man\u0303ana! 東京";
        List<Integer> boundaries = new ArrayList<>();
        MusicTextMotion.gradient(text, -17.25, 200.5, (complete, left, right, blend) -> {
            assertSame(text, complete, "Drawing isolated code points breaks the font's shaped run");
            if (!boundaries.isEmpty()) assertEquals(boundaries.getLast().intValue(), left);
            assertTrue(right > left);
            assertTrue(blend >= .15 && blend <= .7000001);
            boundaries.add(right);
        });
        assertEquals(16, boundaries.size());
        assertEquals(186, boundaries.getLast());
        MusicTextMotion.gradient(text, 0, Double.NaN, (a,b,c,d) -> fail("Invalid metrics"));
    }

    @Test void gradientPreservesBundledFontShapingAndAccentPixelsHeadlessly() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/bloodhelper/fonts/sfprosemibold.otf")) {
            assertNotNull(stream);
            Font font = Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(24f).deriveFont(Map.of(
                    TextAttribute.KERNING, TextAttribute.KERNING_ON, TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
            var context = new FontRenderContext(null, true, true);
            for (String text : List.of("office ffi", "¡Man\u0303ana, corazo\u0301n!", "Don’t stop — AV")) {
                char[] chars = text.toCharArray();
                var shaped = font.layoutGlyphVector(context, chars, 0, chars.length, Font.LAYOUT_LEFT_TO_RIGHT);
                if (text.startsWith("¡Man")) assertTrue(shaped.getNumGlyphs() < text.length(),
                        "Old per-codepoint gradient separates accents composed by the bundled font");
                var plain = new BufferedImage(400, 64, BufferedImage.TYPE_INT_ARGB);
                var gradient = new BufferedImage(400, 64, BufferedImage.TYPE_INT_ARGB);
                var graphics = plain.createGraphics();
                graphics.setColor(Color.WHITE);
                graphics.drawGlyphVector(shaped, 8, 36);
                graphics.dispose();
                MusicTextMotion.gradient(text, 8, shaped.getGlyphPosition(shaped.getNumGlyphs()).getX(),
                        (complete, left, right, blend) -> {
                            var slice = gradient.createGraphics();
                            slice.setClip(left, 0, right - left, 64);
                            slice.setColor(new Color((float) blend, 0, 0));
                            char[] full = complete.toCharArray();
                            slice.drawGlyphVector(font.layoutGlyphVector(context, full, 0, full.length,
                                    Font.LAYOUT_LEFT_TO_RIGHT), 8, 36);
                            slice.dispose();
                        });
                for (int y = 0; y < 64; y++) for (int x = 0; x < 400; x++)
                    assertEquals(plain.getRGB(x, y) >>> 24, gradient.getRGB(x, y) >>> 24, text);
            }
        }
    }

    @Test void shortTextStaysCenteredAndLongTextStartsWithReadableBeginning() {
        assertEquals(30, MusicTextMotion.offset(40,100,99,5,false));
        assertEquals(0, MusicTextMotion.offset(200,100,0,5,false), 1e-8);
        assertEquals(0, MusicTextMotion.offset(200,100,.5,5,true), 1e-8);
    }
    @Test void lyricsMoveLeftWithinTheirRealCueAndStopAtTheEnd() {
        double previous=0;
        for(int i=0;i<=100;i++) {
            double x=MusicTextMotion.offset(220,100,i*.1,6,false);
            assertTrue(x<=previous+1e-8 && x>=-120);previous=x;
        }
        assertEquals(-120,MusicTextMotion.offset(220,100,7,6,false));
    }
    @Test void repeatingMetadataDoesNotJumpOutOfItsClippingWindow() {
        double previous=0;
        for(int i=0;i<3000;i++) {
            double x=MusicTextMotion.offset(250,100,i*.01,0,true);
            assertTrue(x>=-150 && x<=0);
            assertTrue(Math.abs(x-previous)<3);previous=x;
        }
    }
    @Test void malformedMetricsNeverCreateAnInvalidTransform() {
        assertEquals(0,MusicTextMotion.offset(Double.NaN,100,0,0,true));
        assertEquals(0,MusicTextMotion.offset(100,0,0,0,false));
        assertTrue(Double.isFinite(MusicTextMotion.offset(100,50,Double.NaN,3,false)));
    }
}
