package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiLanguage;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Edits Minecraft's real Controls, including mappings supplied by other mods. */
public final class BindManagerScreen extends WaypointFrame {
    private final GuiTextField search = new GuiTextField(0, 0, 200, 25, "");
    private final Map<String, KeyMapping> mappings = new LinkedHashMap<>();
    private List<BindManagerModel.Binding> all = List.of(), visible = List.of();
    private Map<String, List<String>> conflicts = Map.of();
    private Map<String, String> conflictLabels = Map.of();
    private BindManagerModel.Filter filter = BindManagerModel.Filter.BLOODHELPER;
    private KeyMapping capturing;
    private Object languageToken;
    private String language = "", status = "";
    private int pollTicks;
    private boolean suppressCharacter;
    private InputConstants.Key capturedPress;

    public BindManagerScreen(Screen parent) {
        super(parent, tr("Бинды", "Bind Manager"));
        search.setMaxLength(96); search.setTextSize(11); search.setFocused(true);
        search.setResponder(value -> { scroll = 0; applyFilter(); status = ""; });
    }
    public static void open(Screen parent) { Minecraft.getInstance().gui.setScreen(new BindManagerScreen(parent)); }
    public boolean isCapturing() { return capturing != null; }
    @Override protected int preferredPanelWidth() { return 620; }
    @Override protected int preferredPanelHeight() { return listPanelHeight(130, all.size(), 46, 64); }

    @Override protected void init() {
        drainInputs(); rebuild();
        search.setFocused(search.isFocused() && capturing == null);
    }
    @Override public void tick() {
        // Also observes Controls changes by another mod without rebuilding every frame.
        if (++pollTicks % 10 == 0 && changed()) rebuild();
    }
    private boolean changed() {
        if (!language.equals(BloodHelperClient.config().language) || languageToken != UiLanguage.cacheToken()
                || minecraft.options.keyMappings.length != mappings.size()) return true;
        for (var row : all) {
            KeyMapping mapping = mappings.get(row.id());
            if (mapping == null || !mapping.saveString().equals(row.key())) return true;
        }
        return false;
    }
    private void rebuild() {
        language = BloodHelperClient.config().language; languageToken = UiLanguage.cacheToken();
        mappings.clear();
        List<BindManagerModel.Binding> rows = new ArrayList<>();
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            if (mapping == null || mappings.putIfAbsent(mapping.getName(), mapping) != null) continue;
            rows.add(new BindManagerModel.Binding(mapping.getName(), UiLanguage.text(Component.translatable(mapping.getName())),
                    UiLanguage.text(mapping.getCategory().label()), mapping.saveString(), mapping.getDefaultKey().getName(),
                    keyLabel(mapping),
                    mapping.getName().startsWith("key.bloodhelper.") || mapping.getCategory().id().getNamespace().equals("bloodhelper"),
                    mapping.isUnbound()));
        }
        rows.sort(Comparator.comparing((BindManagerModel.Binding row) -> !row.bloodhelper())
                .thenComparing(BindManagerModel.Binding::category, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(BindManagerModel.Binding::label, String.CASE_INSENSITIVE_ORDER));
        all = List.copyOf(rows); conflicts = BindManagerModel.conflicts(all);
        Map<String, String> labels = new LinkedHashMap<>();
        for (var entry : conflicts.entrySet()) labels.put(entry.getKey(),
                entry.getValue().stream().map(id -> UiLanguage.text(Component.translatable(id)))
                        .collect(java.util.stream.Collectors.joining(", ")));
        conflictLabels = Map.copyOf(labels);
        if (capturing != null && !mappings.containsValue(capturing)) capturing = null;
        applyFilter();
    }
    private void applyFilter() { visible = BindManagerModel.filter(all, conflicts, filter, search.getValue()); }
    private void selectFilter(BindManagerModel.Filter next) { filter = next; scroll = 0; applyFilter(); }
    private String keyLabel(KeyMapping mapping) {
        if (mapping.isUnbound()) return "None";
        String key = UiLanguage.text(mapping.getTranslatedKeyMessage());
        if (BindManagerModel.debugChord(mapping.getName())) {
            var modifier = minecraft.options.keyDebugModifier;
            return (modifier.isUnbound() ? "None" : UiLanguage.text(modifier.getTranslatedKeyMessage())) + " + " + key;
        }
        return key;
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Бинды", "Bind Manager"), mx, my);
        int fieldWidth = Math.max(60, panelWidth - 28);
        UiDraw.border(g, left + 14, top + 44, fieldWidth, 27, 5, ThemeColors.surface(0xFF15151C),
                search.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF777787));
        search.setX(left + 21); search.setY(top + 45); search.setWidth(fieldWidth - 14); search.setHeight(25);
        search.setHint(tr("Поиск действия или клавиши", "Search actions or keys"));
        search.render(g, mx, my, delta);
        int tabWidth = Math.max(55, Math.min(155, (panelWidth - 40) / 3));
        String[] labels = {"BLOODHELPER", tr("Все", "All"), tr("Конфликты", "Conflicts") + " · " + conflicts.size()};
        var filters = BindManagerModel.Filter.values();
        for (int i = 0; i < filters.length; i++) {
            var selected = filters[i]; int tabX = left + 14 + i * (tabWidth + 6);
            button(g, tabX, top + 79, tabWidth, labels[i], mx, my, () -> selectFilter(selected));
            if (filter == selected) UiDraw.rounded(g, tabX + 6, top + 101, tabWidth - 12, 2, 1, ThemeColors.accent());
        }
        String hint = capturing == null ? status : tr("Нажми клавишу или кнопку мыши · Esc — отмена", "Press a key or mouse button · Esc cancels");
        if (!hint.isEmpty()) CustomFont.regular().draw(g, CustomFont.regular().ellipsize(hint, 10, panelWidth - 28), left + 14, top + 111, 10, MUTED);
        bodyTop = top + 130;
        int rowHeight = 46, contentHeight = visible.size() * rowHeight;
        maximumScroll = Math.max(0, contentHeight - Math.max(1, bodyBottom - bodyTop)); scroll = Math.clamp(scroll, 0, maximumScroll);
        String hoveredConflict = null;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (visible.isEmpty()) text(g, filter == BindManagerModel.Filter.CONFLICTS && search.getValue().isBlank()
                    ? tr("Конфликтов нет", "No conflicts") : tr("Ничего не найдено", "No matches"), left + 20, bodyTop + 15, MUTED);
            for (int i = Math.max(0, scroll / rowHeight); i < visible.size(); i++) {
                int y = bodyTop + i * rowHeight - scroll;
                if (y >= bodyBottom) break;
                var row = visible.get(i); KeyMapping mapping = mappings.get(row.id());
                boolean collision = conflicts.containsKey(row.id());
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, 41, 5, ThemeColors.surface(0xFF25252C));
                if (capturing == mapping) UiDraw.outline(g, left + 14, y, panelWidth - 28, 41, 5, ThemeColors.accent());
                int keyWidth = Math.max(48, Math.min(112, panelWidth / 5));
                int resetWidth = Math.max(38, Math.min(60, panelWidth / 10));
                int clearWidth = 39, gap = 5, resetX = left + panelWidth - 23 - resetWidth;
                int clearX = resetX - gap - clearWidth, keyX = clearX - gap - keyWidth;
                int textWidth = Math.max(8, keyX - left - 33);
                CustomFont.medium().draw(g, CustomFont.medium().ellipsize(row.label(), 11, textWidth), left + 23, y + 6, 11, TEXT);
                String subtitle = collision ? tr("Совпадает: ", "Also: ") + conflictLabels.get(row.id()) : row.category();
                CustomFont.regular().draw(g, CustomFont.regular().ellipsize(subtitle, 9, textWidth), left + 23, y + 24, 9, MUTED);
                if (collision) UiDraw.rounded(g, left + 15, y + 8, 2, 25, 1, ThemeColors.accent());
                if (y + 10 >= bodyTop && y + 31 <= bodyBottom) {
                    button(g, keyX, y + 10, keyWidth, capturing == mapping ? tr("Жду…", "Waiting…") : row.keyLabel(), mx, my, () -> beginCapture(mapping));
                    button(g, clearX, y + 10, clearWidth, "None", mx, my, () -> assign(mapping, InputConstants.UNKNOWN));
                    if (!mapping.isDefault()) button(g, resetX, y + 10, resetWidth, tr("Сброс", "Reset"), mx, my,
                            () -> assign(mapping, mapping.getDefaultKey()));
                }
                if (collision && mx >= left + 14 && mx < left + panelWidth - 14 && my >= Math.max(bodyTop, y) && my < Math.min(bodyBottom, y + 41))
                    hoveredConflict = row.label() + " · " + tr("Совпадает: ", "Also: ") + conflictLabels.get(row.id());
            }
        } finally { g.disableScissor(); }
        scrollbar(g, contentHeight);
        footer(g, capturing == null ? tr("Сохраняется в управлении Minecraft", "Saved in Minecraft Controls")
                : tr("Delete / Backspace — убрать бинд", "Delete / Backspace clears the bind"));
        if (hoveredConflict != null && capturing == null) tooltip(g, hoveredConflict, mx, my);
    }
    private void tooltip(GuiGraphicsExtractor g, String label, int mx, int my) {
        int maxWidth = Math.max(30, Math.min(360, width - 28));
        List<String> lines = CustomFont.regular().wrap(label, 10, maxWidth - 18);
        int w = 20;
        for (String line : lines) w = Math.max(w, (int)Math.ceil(CustomFont.regular().width(line, 10)) + 18);
        int h = lines.size() * 13 + 14;
        int x = Math.clamp(mx + 10, 8, Math.max(8, width - w - 8)), y = Math.max(8, Math.min(my + 14, height - h - 8));
        UiDraw.border(g, x, y, w, h, 6, ThemeColors.surface(0xFF222229), ThemeColors.surface(0xFF777787));
        for (int i = 0; i < lines.size(); i++) CustomFont.regular().draw(g, lines.get(i), x + 9, y + 7 + i * 13, 10, TEXT);
    }
    private void beginCapture(KeyMapping mapping) {
        capturing = mapping; status = ""; search.setFocused(false); suppressCharacter = false; drainInputs();
    }
    private void assign(KeyMapping mapping, InputConstants.Key key) {
        if (mapping == null) return;
        mapping.setKey(key); KeyMapping.resetMapping(); capturing = null; suppressCharacter = true;
        drainInputs(); minecraft.options.save();
        status = UiLanguage.text(Component.translatable(mapping.getName())) + " · "
                + (mapping.isUnbound() ? "None" : UiLanguage.text(mapping.getTranslatedKeyMessage()));
        rebuild();
    }
    /** Raw keyboard interception prevents F2/F11/debug shortcuts from firing before Screen handlers. */
    public static boolean captureKeyboard(Minecraft client, long window, int action, KeyEvent event) {
        if (window != client.getWindow().handle() || !(client.gui.screen() instanceof BindManagerScreen screen)) return false;
        InputConstants.Key physical = InputConstants.getKey(event);
        if (screen.capturedPress != null && screen.capturedPress.equals(physical) && action != com.mojang.blaze3d.platform.InputConstants.PRESS) {
            if (action == com.mojang.blaze3d.platform.InputConstants.RELEASE) screen.capturedPress = null;
            return true;
        }
        if (!screen.isCapturing()) return false;
        if (action == com.mojang.blaze3d.platform.InputConstants.PRESS) { screen.capturedPress = physical; screen.keyPressed(event); }
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (capturing != null) {
            if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { capturing = null; status = ""; drainInputs(); }
            else assign(capturing, event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE
                    ? InputConstants.UNKNOWN : InputConstants.getKey(event));
            return true;
        }
        suppressCharacter = false;
        if (search.keyPressed(event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) { return suppressCharacter || capturing != null || search.charTyped(event) || super.charTyped(event); }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        if (capturing != null) { assign(capturing, InputConstants.Type.MOUSE.getOrCreate(event.button())); return true; }
        suppressCharacter = false;
        if (search.mouseClicked(event, doubled)) return true;
        return super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        return capturing != null || search.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) { return search.mouseReleased(event) || super.panelMouseReleased(event); }
    @Override protected boolean panelMouseScrolled(double x, double y, double horizontal, double vertical) {
        return capturing != null || super.panelMouseScrolled(x, y, horizontal, vertical);
    }
    @Override public void removed() { capturing = null; capturedPress = null; drainInputs(); super.removed(); }
    @Override public void onClose() { capturing = null; drainInputs(); super.onClose(); }
    private void drainInputs() {
        if (minecraft.options == null) return;
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            mapping.setDown(false);
            while (mapping.consumeClick()) { /* capture must not queue an in-game action */ }
        }
    }
}
