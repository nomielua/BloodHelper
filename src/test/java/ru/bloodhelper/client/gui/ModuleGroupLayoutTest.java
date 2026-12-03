package ru.bloodhelper.client.gui;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModuleGroupLayoutTest {
    @Test void nextCategoryStartsBelowBothColumnsEvenWhenOneCardIsExpanded() {
        var entries = List.of(
                new ModuleGroupLayout.Entry<>(ModuleCategory.COMBAT, "timer", 310),
                new ModuleGroupLayout.Entry<>(ModuleCategory.COMBAT, "armor", 59),
                new ModuleGroupLayout.Entry<>(ModuleCategory.COMBAT, "effects", 59),
                new ModuleGroupLayout.Entry<>(ModuleCategory.VISUALS, "watermark", 59));
        var layout = ModuleGroupLayout.create(entries, 78, 274, 20);
        assertEquals(2, layout.headers().size());
        assertEquals(3, layout.headers().getFirst().count());
        var timer = layout.positions().get(0);
        var armor = layout.positions().get(1);
        var effects = layout.positions().get(2);
        assertEquals(timer.y(), armor.y());
        assertEquals(294, armor.x());
        assertEquals(timer.y() + 310 + ModuleGroupLayout.CARD_GAP, effects.y());
        assertEquals(effects.y() + 59 + ModuleGroupLayout.GROUP_GAP, layout.headers().get(1).y());
        assertEquals(layout.headers().get(1).y() + ModuleGroupLayout.HEADER_HEIGHT,
                layout.positions().get(3).y());
        assertEquals(layout.positions().get(3).y() + 59, layout.bottom());
    }

    @Test void filteredGroupsHaveNoEmptyHeadersOrReservedColumns() {
        var entries = List.of(
                new ModuleGroupLayout.Entry<>(ModuleCategory.MUSIC, "island", 80),
                new ModuleGroupLayout.Entry<>(ModuleCategory.VISUALS, "watermark", 59));
        var layout = ModuleGroupLayout.create(entries, 78, 274, 20);
        assertEquals(List.of(ModuleCategory.VISUALS, ModuleCategory.MUSIC),
                layout.headers().stream().map(ModuleGroupLayout.Header::category).toList());
        assertEquals(List.of("watermark", "island"),
                layout.positions().stream().map(ModuleGroupLayout.Position::item).toList());
        assertTrue(layout.positions().stream().allMatch(position -> position.x() == 0));
        assertEquals(78, layout.headers().getFirst().y());
    }

    @Test void emptySearchResultsProduceNoScrollSpace() {
        var layout = ModuleGroupLayout.create(List.of(), 78, 274, 20);
        assertTrue(layout.headers().isEmpty());
        assertTrue(layout.positions().isEmpty());
        assertEquals(78, layout.bottom());
    }

    @Test void expandedCardsRemainInsideTheirGroupAndEveryEntryAppearsOnce() {
        var entries = new java.util.ArrayList<ModuleGroupLayout.Entry<Integer>>();
        int next = 0;
        for (var category : ModuleCategory.values()) for (int i = 0; i < 5; i++)
            entries.add(new ModuleGroupLayout.Entry<>(category, next++, 59 + i * 91));
        var layout = ModuleGroupLayout.create(entries, 78, 274, 20);
        assertEquals(entries.size(), layout.positions().size());
        assertEquals(entries.size(), layout.positions().stream().map(ModuleGroupLayout.Position::item).distinct().count());
        for (var position : layout.positions()) {
            var entry = entries.get(position.item());
            int categoryIndex = entry.category().ordinal();
            assertTrue(position.y() >= layout.headers().get(categoryIndex).y() + ModuleGroupLayout.HEADER_HEIGHT);
            if (categoryIndex + 1 < layout.headers().size())
                assertTrue(position.y() + entry.height() < layout.headers().get(categoryIndex + 1).y());
            assertTrue(position.y() + entry.height() <= layout.bottom());
        }
    }
}
