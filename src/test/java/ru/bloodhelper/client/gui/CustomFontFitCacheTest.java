package ru.bloodhelper.client.gui;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CustomFontFitCacheTest {
    @Test void cachedWrapAndEllipsisStillRespectExactSizeWidthAndUnicodeBoundaries() {
        var font = CustomFont.regular();
        String text = "Длинное название модуля 日本語 office e\u0301";
        String truncated = font.ellipsize(text, 12, 80);
        assertSame(truncated, font.ellipsize(text, 12, 80));
        assertTrue(font.width(truncated, 12) <= 80.001);
        assertNotEquals(truncated, font.ellipsize(text, 12, 160));
        List<String> lines = font.wrap(text, 12, 80);
        assertSame(lines, font.wrap(text, 12, 80));
        assertThrows(UnsupportedOperationException.class, () -> lines.add("mutable"));
        for (String line : lines) assertTrue(font.width(line, 12) <= 80.001);
        assertEquals(text.replace(" ", ""), String.join("", lines).replace(" ", ""));
    }
    @Test void singleLineFastPathAndMultilineWidthUseTheSameShaping() {
        var font = CustomFont.medium();
        String latin = "AV office";
        String mixed = "Тест 日本語";
        float width = Math.max(font.width(latin, 14), font.width(mixed, 14));
        assertEquals(width, font.width(latin + "\r\n" + mixed, 14));
        assertEquals(font.width("A    B", 14), font.width("A\tB", 14));
        assertEquals(width * 2, font.width(latin + "\n" + mixed, 28));
    }
}
