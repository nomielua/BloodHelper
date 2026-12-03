package ru.bloodhelper.client.gui;

import java.util.ArrayList;
import java.util.List;

/** Two independent card columns, with every new section below both previous columns. */
public final class ModuleGroupLayout {
    public static final int HEADER_HEIGHT = 26, CARD_GAP = 8, GROUP_GAP = 16;
    public record Entry<T>(ModuleCategory category, T item, int height) {}
    public record Position<T>(T item, int x, int y) {}
    public record Header(ModuleCategory category, int y, int count) {}
    public record Layout<T>(List<Header> headers, List<Position<T>> positions, int bottom) {}
    private ModuleGroupLayout() {}

    public static <T> Layout<T> create(List<Entry<T>> entries, int top, int columnWidth, int columnGap) {
        var headers = new ArrayList<Header>();
        var positions = new ArrayList<Position<T>>();
        int bottom = top;
        for (var category : ModuleCategory.values()) {
            var group = entries.stream().filter(entry -> entry.category() == category).toList();
            if (group.isEmpty()) continue;
            int headerY = headers.isEmpty() ? top : bottom + GROUP_GAP;
            headers.add(new Header(category, headerY, group.size()));
            int[] columns = {headerY + HEADER_HEIGHT, headerY + HEADER_HEIGHT};
            for (int i = 0; i < group.size(); i++) {
                var entry = group.get(i);
                int column = i % 2;
                positions.add(new Position<>(entry.item(), column * (columnWidth + columnGap), columns[column]));
                columns[column] += Math.max(1, entry.height()) + CARD_GAP;
            }
            bottom = Math.max(columns[0], columns[1]) - CARD_GAP;
        }
        return new Layout<>(List.copyOf(headers), List.copyOf(positions), bottom);
    }
}
