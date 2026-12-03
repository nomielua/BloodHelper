package ru.bloodhelper.client.circles;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DominantColorTest {
    @Test
    void transparentPixelsDoNotPolluteTheColor() {
        assertEquals(0x28B4E8, DominantColor.extract(3, 1,
                (x, y) -> x == 1 ? 0xFF28B4E8 : 0x00FF0000));
    }

    @Test
    void prefersColoredFillOverDarkOutline() {
        assertEquals(0x33BB66, DominantColor.extract(8, 8,
                (x, y) -> x >= 2 && x < 6 && y >= 2 && y < 6 ? 0xFF33BB66 : 0xFF111111));
    }

    @Test
    void ignoresWhiteHighlightsWhenColoredBodyDominates() {
        assertEquals(0xBB55EE, DominantColor.extract(10, 1,
                (x, y) -> x < 6 ? 0xFFBB55EE : 0xFFFFFFFF));
    }

    @Test
    void extractsBadgeColorEvenWhenWhiteLetteringCoversMostPixels() {
        assertEquals(0x550066, DominantColor.extract(10, 1,
                (x, y) -> x < 7 ? 0xFFFFFFFF : 0xFF550066));
    }

    @Test
    void aTinyColoredSpeckDoesNotRecolorANeutralIcon() {
        assertEquals(0xFFFFFF, DominantColor.extract(20, 1,
                (x, y) -> x == 0 ? 0xFFFF0000 : 0xFFFFFFFF));
    }

    @Test
    void combinesNearbyShadesInsteadOfSelectingAnUnrelatedFlatColor() {
        int[] pixels = {0xFFCC2222, 0xFFAA1818, 0xFFEE3535, 0xFFBB2020, 0xFF22CC22, 0xFF22CC22};
        int color = DominantColor.extract(pixels.length, 1, (x, y) -> pixels[x]);
        assertTrue((color >> 16 & 255) > (color >> 8 & 255) * 3);
    }

    @Test
    void supportsWhiteAndBlackIcons() {
        assertEquals(0xFFFFFF, DominantColor.extract(2, 2, (x, y) -> 0xFFFFFFFF));
        assertEquals(0, DominantColor.extract(2, 2, (x, y) -> 0xFF000000));
    }

    @Test
    void missingAndTransparentImagesHaveNoColor() {
        assertEquals(DominantColor.UNKNOWN, DominantColor.extract(0, 0, (x, y) -> 0));
        assertEquals(DominantColor.UNKNOWN, DominantColor.extract(4, 4, (x, y) -> 0x00FFFFFF));
    }

    @Test
    void usesAlphaToWeighPixels() {
        assertEquals(0xEE2233, DominantColor.extract(4, 1,
                (x, y) -> x == 0 ? 0xFFEE2233 : 0x2022EE33));
    }

    @Test
    void multipliesTextureColorByTextTint() {
        assertEquals(0x123456, DominantColor.tint(0xFFFFFF, 0x123456));
        assertEquals(0x804020, DominantColor.tint(0x804020, 0xFFFFFF));
        assertEquals(0x402010, DominantColor.tint(0x804020, 0x808080));
    }
}
