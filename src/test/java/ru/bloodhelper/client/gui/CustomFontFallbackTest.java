package ru.bloodhelper.client.gui;

import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.awt.font.TextAttribute;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CustomFontFallbackTest {
    private static final List<String> MIXED = List.of(
            "BLOODHELPER 日本語 かな カナ 中文 한국어 Кириллица",
            "空を見上げて、新しい一日。",
            "简体中文，繁體中文！音楽とゲーム",
            "한글 가사 테스트 한",
            "AV 日本語 office e\u0301 か\u3099 To");

    @Test void asianLyricsUseRealBundledGlyphsWithNoMissingGlyphSubstitution() {
        assertEquals("BloodHelper CJK Regular", BundledFontFallback.font().getFontName(java.util.Locale.ROOT));
        for (CustomFont font : List.of(CustomFont.regular(), CustomFont.medium())) {
            for (String text : MIXED) {
                assertTrue(text.codePoints().allMatch(font::supportsCodePoint), text);
                var layout = font.layout(text);
                assertTrue(Arrays.stream(layout.codes()).anyMatch(key -> BundledFontFallback.face(key) == 1));
                for (long key : layout.codes()) {
                    if (BundledFontFallback.face(key) == 1)
                        assertNotEquals(BundledFontFallback.font().getMissingGlyphCode(), (int) key, text);
                }
            }
        }
    }

    @Test void originalLatinAndCyrillicRemainTheSameShapedFontIncludingLigatures() throws Exception {
        for (String file : List.of("sfpromedium.otf", "sfprosemibold.otf")) {
            var font = file.equals("sfpromedium.otf") ? CustomFont.regular() : CustomFont.medium();
            try (var stream = getClass().getResourceAsStream("/assets/bloodhelper/fonts/" + file)) {
                var original = Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(CustomFont.METRIC_EM)
                        .deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON,
                                TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
                for (String text : List.of("AVATAR To office ffi", "Кириллица ЯяЁё", "a\u0301e\u0301", "3… 2… 1… ∞")) {
                    char[] characters = text.toCharArray();
                    var expected = original.layoutGlyphVector(CustomFont.FRC, characters, 0,
                            characters.length, Font.LAYOUT_LEFT_TO_RIGHT);
                    var actual = font.layout(text);
                    assertEquals(expected.getNumGlyphs(), actual.codes().length, text);
                    for (int i = 0; i < expected.getNumGlyphs(); i++) {
                        assertEquals(BundledFontFallback.glyphKey(0, expected.getGlyphCode(i)), actual.codes()[i]);
                        assertEquals(expected.getGlyphPosition(i).getX() / CustomFont.METRIC_EM, actual.x()[i], .00001);
                    }
                    assertEquals(expected.getGlyphPosition(expected.getNumGlyphs()).getX() / CustomFont.METRIC_EM,
                            actual.advance(), .00001);
                }
            }
        }
    }

    @Test void mixedLayoutsHaveConsistentWidthsCaretsWrappingAndScale() {
        for (CustomFont font : List.of(CustomFont.regular(), CustomFont.medium())) {
            for (String text : MIXED) {
                float[] carets = font.caretAdvances(text, 14);
                assertEquals(text.length() + 1, carets.length);
                assertEquals(font.width(text, 14), carets[text.length()], .0001);
                for (int i = 1; i < carets.length; i++)
                    assertTrue(carets[i] >= carets[i - 1], text + " at " + i);
                assertEquals(font.width(text, 14) * 2, font.width(text, 28), .0001);
                assertTrue(font.width(font.ellipsize(text, 14, 60), 14) <= 60.001);
                assertEquals(text.replace(" ", ""), String.join("", font.wrap(text, 14, 70)).replace(" ", ""));
                for (String line : font.wrap(text, 14, 70)) assertTrue(font.width(line, 14) <= 70.001, line);
            }
        }
    }

    @Test void supplementaryCjkCodepointsAndVariationSelectorsNeverSplitSurrogates() {
        String rare = new String(Character.toChars(0x2000B));
        String selector = new String(Character.toChars(0xE0100));
        String text = "A" + rare + "葛" + selector + "B";
        var font = CustomFont.regular();
        assertTrue(font.supportsCodePoint(0x2000B));
        float[] carets = font.caretAdvances(text, 14);
        assertEquals(carets[1], carets[2], 0, "Surrogate interior uses leading caret");
        assertEquals(carets[4], carets[5], 0, "Selector surrogate interior uses leading caret");
        assertEquals(font.width(text, 14), carets[text.length()], .0001);
        assertEquals(carets[4], carets[6], .0001, "Variation selector creates no extra advance");
    }

    @Test void repeatedTextReusesCachedShapingAndCacheHasABound() {
        var font = CustomFont.regular();
        var original = font.layout(MIXED.getFirst());
        assertSame(original, font.layout(MIXED.getFirst()));
        for (int i = 0; i < 520; i++) font.layout("bounded-cache-" + i);
        assertNotSame(original, font.layout(MIXED.getFirst()));
    }

    @Test void glyphKeysKeepSameNumericGlyphOfDifferentFontsSeparate() {
        assertNotEquals(BundledFontFallback.glyphKey(0, 42), BundledFontFallback.glyphKey(1, 42));
    }
}
