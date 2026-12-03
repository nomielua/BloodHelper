package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ShulkerPreviewSettings;
import static org.junit.jupiter.api.Assertions.*;

class ShulkerPreviewLayoutTest {
    @Test void startsDisabledAndRejectsCorruptScale() {
        var settings = new ShulkerPreviewSettings();
        assertFalse(settings.enabled); assertEquals(1, settings.scale);
        for (double value : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            settings.scale = value; settings.sanitize(); assertEquals(1, settings.scale);
        }
        settings.scale = -1; settings.sanitize(); assertEquals(.5, settings.scale);
        settings.scale = 20; settings.sanitize(); assertEquals(2, settings.scale);
    }

    @Test void preservesEveryGridPositionIncludingLastSlot() {
        for (int slot = 0; slot < 27; slot++) {
            assertEquals(4 + slot % 9 * 18, ShulkerPreviewLayout.slotX(slot));
            assertEquals(4 + slot / 9 * 18, ShulkerPreviewLayout.slotY(slot));
            assertTrue(ShulkerPreviewLayout.slotX(slot) + 16 <= ShulkerPreviewLayout.WIDTH - 4);
            assertTrue(ShulkerPreviewLayout.slotY(slot) + 16 <= ShulkerPreviewLayout.HEIGHT - 4);
        }
        assertThrows(IndexOutOfBoundsException.class, () -> ShulkerPreviewLayout.slotX(27));
        assertThrows(IndexOutOfBoundsException.class, () -> ShulkerPreviewLayout.slotY(-1));
    }

    @Test void scaledGridReportsExactBoundsToNativeTooltipPositioner() {
        var normal = ShulkerPreviewLayout.fit(1, 640, 400);
        assertEquals(170, normal.width()); assertEquals(62, normal.height());
        var large = ShulkerPreviewLayout.fit(2, 640, 400);
        assertEquals(340, large.width()); assertEquals(124, large.height());
        var tiny = ShulkerPreviewLayout.fit(.5, 640, 400);
        assertEquals(85, tiny.width()); assertEquals(31, tiny.height());
    }

    @Test void shrinksToScreenWithoutLosingSlotsAtLargeMinecraftGuiScale() {
        for (int width : new int[] {96, 128, 200, 320}) {
            for (int height : new int[] {80, 100, 200}) {
                var layout = ShulkerPreviewLayout.fit(2, width, height);
                assertTrue(layout.width() <= width - 16, "width=" + width);
                assertTrue(layout.height() <= height - 48, "height=" + height);
                assertTrue(layout.scale() > 0);
            }
        }
    }
}
