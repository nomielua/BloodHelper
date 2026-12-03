package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.AbilityGuideSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class AbilityGuideScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 23, "");
    private final GuiTextField notes = new GuiTextField(0, 0, 100, 23, "");
    private AbilityGuideSettings.Entry selected;
    private List<String> wrappedDescription = List.of();
    private int wrapWidth = -1;
    private String message = "";
    private List<AbilityGuideSettings.Entry> librarySource;
    private List<AbilityGuideSettings.Entry> libraryRows = List.of();
    private String libraryQuery = "";
    @Override protected int preferredPanelHeight() {
        return selected == null ? listPanelHeight(80, BloodHelperClient.config().abilityGuide.entries.size(), 42, 64) : 410;
    }

    public AbilityGuideScreen(Screen parent, AbilityGuideSettings.Entry entry) {
        super(parent, "Ability Guide");
        search.setTextSize(11); search.setMaxLength(128); search.setResponder(v -> scroll = 0);
        notes.setTextSize(11); notes.setMaxLength(384);
        select(entry);
    }
    private void select(AbilityGuideSettings.Entry entry) {
        selected = entry; scroll = 0; wrapWidth = -1;
        notes.setValue(entry == null ? "" : entry.notes);
        notes.setFocused(false); search.setFocused(false);
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Справочник способностей", "Ability Guide"), mx, my);
        int rowY = top + 46;
        button(g, left + 14, rowY, 96, tr("Предмет в руке", "Held item"), mx, my, () -> {
            var captured = AbilityGuideModule.captureHeld();
            if (captured == null) message = tr("Включи модуль и возьми предмет с описанием.", "Enable the module and hold an item with a description.");
            else { select(captured); message = ""; }
        });
        button(g, left + 116, rowY, 80, tr("Все записи", "All entries"), mx, my, () -> select(null));
        bodyTop = top + 80;
        if (selected == null) renderLibrary(g, mx, my, delta);
        else renderEntry(g, mx, my, delta);
        footer(g, message.isEmpty() ? tr("Описания от сервера · Заметки хранятся только у тебя", "Server-provided descriptions · Notes stay on your device") : message);
    }
    private void renderLibrary(GuiGraphicsExtractor g, int mx, int my, float delta) {
        search.setHint(tr("Поиск по названию или описанию", "Search names or descriptions"));
        field(g, search, left + 222, top + 45, Math.max(20, panelWidth - 238), mx, my, delta);
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        var source = BloodHelperClient.config().abilityGuide.entries;
        if (librarySource != source || !libraryQuery.equals(query)) {
            librarySource = source; libraryQuery = query;
            libraryRows = source.stream().filter(e -> query.isBlank()
                    || e.name.toLowerCase(Locale.ROOT).contains(query)
                    || e.description.stream().anyMatch(line -> line.toLowerCase(Locale.ROOT).contains(query))).toList();
        }
        var rows = libraryRows;
        maximumScroll = Math.max(0, rows.size() * 42 - (bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            int y = bodyTop - scroll;
            if (rows.isEmpty()) for (String line : wrap(tr("Возьми легендарку в руку и нажми «Предмет в руке». Здесь сохранятся её описание и твои заметки.", "Hold a legendary item and press Held item to save its description and your notes here."), panelWidth - 44)) {
                text(g, line, left + 20, y + 10, MUTED); y += 16;
            }
            for (var entry : rows) {
                if (y + 40 > bodyTop && y < bodyBottom) {
                    UiDraw.rounded(g, left + 14, y, panelWidth - 30, 37, 7, ThemeColors.surface(0xFF292B31));
                    var id = Identifier.tryParse(entry.itemId);
                    if (id != null) g.item(new ItemStack(BuiltInRegistries.ITEM.getValue(id)), left + 22, y + 10);
                    text(g, CustomFont.regular().ellipsize(entry.name, 11, Math.max(1, panelWidth - 155)), left + 47, y + 12, TEXT);
                    // Only full buttons are interactive: clipped rows cannot steal footer clicks.
                    if (y >= bodyTop && y + 37 <= bodyBottom)
                        button(g, left + panelWidth - 89, y + 8, 61, tr("Открыть", "Open"), mx, my, () -> select(entry));
                }
                y += 42;
            }
        } finally { g.disableScissor(); }
        scrollbar(g, rows.size() * 42);
    }
    private void renderEntry(GuiGraphicsExtractor g, int mx, int my, float delta) {
        if (wrapWidth != panelWidth) {
            var lines = new ArrayList<String>();
            for (String value : selected.description) lines.addAll(wrap(value, Math.max(1, panelWidth - 44)));
            if (lines.isEmpty()) lines.addAll(wrap(tr("У предмета нет описания способностей. Можно добавить свою заметку ниже.", "This item has no ability description. You can add a note below."), Math.max(1, panelWidth - 44)));
            wrappedDescription = List.copyOf(lines); wrapWidth = panelWidth;
        }
        int noteTop = bodyBottom - 57;
        int viewportBottom = Math.max(bodyTop + 1, noteTop - 9);
        maximumScroll = Math.max(0, 32 + wrappedDescription.size() * 16 - (viewportBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, viewportBottom);
        try {
            int y = bodyTop - scroll;
            CustomFont.medium().draw(g, CustomFont.medium().ellipsize(selected.name, 14, panelWidth - 44), left + 20, y, 14, TEXT);
            y += 30;
            for (String line : wrappedDescription) {
                if (y + 16 > bodyTop && y < viewportBottom) text(g, line, left + 20, y, MUTED);
                y += 16;
            }
        } finally { g.disableScissor(); }
        text(g, tr("Моя заметка", "My note"), left + 18, noteTop, MUTED);
        notes.setHint(tr("Например: удобнее использовать после рывка", "Your own reminder"));
        field(g, notes, left + 14, noteTop + 17, Math.max(20, panelWidth - 126), mx, my, delta);
        button(g, left + panelWidth - 103, noteTop + 18, 88, tr("Сохранить", "Save note"), mx, my, () -> {
            selected.notes = AbilityGuideSettings.clean(notes.getValue(), 384);
            BloodHelperClient.saveConfig(); message = tr("Заметка сохранена", "Note saved"); notes.setFocused(false);
        });
        button(g, left + panelWidth - 104, top + 46, 90, tr("Удалить запись", "Delete entry"), mx, my, () -> {
            BloodHelperClient.config().abilityGuide.entries.removeIf(e -> e.id.equals(selected.id));
            BloodHelperClient.saveConfig(); select(null);
        });
    }
    private static void field(GuiGraphicsExtractor g, GuiTextField field, int x, int y, int w, int mx, int my, float delta) {
        field.setX(x + 8); field.setY(y + 1); field.setWidth(Math.max(1, w - 16));
        UiDraw.rounded(g, x, y, w, 25, 6, ThemeColors.surface(0xFF14171D));
        field.render(g, mx, my, delta);
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) {
        GuiTextField input = selected == null ? search : notes;
        if (input.mouseClicked(e, doubled)) return true;
        return super.panelMouseClicked(e, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) { return (selected == null ? search : notes).mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) { return (selected == null ? search : notes).mouseReleased(e) || super.panelMouseReleased(e); }
    @Override public boolean keyPressed(KeyEvent e) { return (selected == null ? search : notes).keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return (selected == null ? search : notes).charTyped(e) || super.charTyped(e); }
}
