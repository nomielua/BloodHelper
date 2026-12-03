package ru.bloodhelper.client.modules;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.CooldownReadySettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Native cooldown groups can be selected once and remain selected after changing held items. */
public final class CooldownReadyScreen extends ModuleDetailScreen {
    private final GuiTextField search = new GuiTextField(0, 0, 100, 23, "");
    private List<CooldownReadyModule.Group> rows = List.of();
    private int seenRevision = -1;
    private String query = null, language;
    private CooldownReadySettings source;
    private String message = "";
    private int groupCount;
    @Override protected int preferredPanelWidth() { return 620; }
    @Override protected int preferredPanelHeight() { return listPanelHeight(101, groupCount, 49, 82); }

    public CooldownReadyScreen(Screen parent) {
        super(parent, "Cooldown Ready");
        search.setTextSize(11); search.setMaxLength(128); search.setResponder(value -> scroll = 0);
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var config = BloodHelperClient.config(); var settings = config.cooldownReady;
        String nextQuery = search.getValue().strip().toLowerCase(Locale.ROOT);
        if (source != settings || seenRevision != CooldownReadyModule.knownRevision()
                || !nextQuery.equals(query) || !config.language.equals(language)) {
            source = settings; seenRevision = CooldownReadyModule.knownRevision(); query = nextQuery; language = config.language;
            var groups = CooldownReadyModule.groups();
            groupCount = groups.size();
            rows = groups.stream().filter(group -> query.isEmpty()
                    || group.label().toLowerCase(Locale.ROOT).contains(query) || group.id().contains(query)).toList();
        }
        frame(g, tr("Готовность перезарядки", "Cooldown Ready"), mx, my);
        button(g, left + 14, top + 46, 166,
                settings.onlySelected ? tr("Только выбранные", "Selected groups only") : tr("Все перезарядки", "All cooldown groups"),
                mx, my, () -> { settings.onlySelected = !settings.onlySelected; BloodHelperClient.saveConfig(); });
        search.setX(left + 197); search.setY(top + 46); search.setWidth(Math.max(1, panelWidth - 218));
        search.setHint(tr("Название или группа", "Item or group"));
        UiDraw.rounded(g, left + 190, top + 44, Math.max(1, panelWidth - 205), 25, 6, ThemeColors.surface(0xFF14171D));
        search.render(g, mx, my, delta);
        text(g, tr("Выбери группы для уведомлений. Общая группа означает общее КД.",
                "Select groups for alerts. Items in the same group share a cooldown."), left + 16, top + 79, MUTED);
        bodyTop = top + 101;
        maximumScroll = Math.max(0, rows.size() * 49 - (bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            int y = bodyTop - scroll;
            if (rows.isEmpty()) {
                String empty = query.isEmpty()
                        ? tr("Включи модуль и используй предмет с перезарядкой. Его группа появится здесь. Уже выбранные группы сохраняются после смены предмета и выхода из игры.",
                        "Enable this module and use an item with a cooldown to discover its group here. Selected groups stay saved after changing items or leaving the game.")
                        : tr("Ничего не найдено.", "No matching groups.");
                for (String line : wrap(empty, panelWidth - 44)) { text(g, line, left + 20, y + 12, MUTED); y += 16; }
            }
            for (CooldownReadyModule.Group group : rows) {
                if (y + 45 > bodyTop && y < bodyBottom) {
                    boolean selected = settings.selectedGroups.contains(group.id());
                    UiDraw.rounded(g, left + 14, y, panelWidth - 30, 44, 7, ThemeColors.surface(0xFF292B31));
                    int boxX = left + 25, boxY = y + 14;
                    UiDraw.rounded(g, boxX, boxY, 16, 16, 5,
                            selected ? UiDraw.alpha(config.accent, 75) : ThemeColors.surface(0xFF151820));
                    UiDraw.outline(g, boxX, boxY, 16, 16, 5,
                            selected ? config.accent : ThemeColors.surface(0xFF666671));
                    if (selected) UiIcons.draw(g, "check", boxX, boxY, 16, config.accent);
                    text(g, CustomFont.regular().ellipsize(group.label(), 11, panelWidth - 83), left + 52, y + 7, TEXT);
                    CustomFont.regular().draw(g, CustomFont.regular().ellipsize(group.id(), 9, panelWidth - 83), left + 52, y + 26, 9, MUTED);
                    if (y >= bodyTop && y + 44 <= bodyBottom)
                        actions.add(new Action(left + 14, y, panelWidth - 30, 44, () -> select(group.id())));
                }
                y += 49;
            }
        } finally { g.disableScissor(); }
        scrollbar(g, rows.size() * 49);
        footer(g, !message.isEmpty() ? message : tr("Выбрано: ", "Selected: ") + settings.selectedGroups.size()
                + tr(" · PvP не учитывается · Уведомления не зависят от модуля Notifications", " · PvP excluded · Independent of the Notifications module"));
    }

    private void select(String id) {
        var settings = BloodHelperClient.config().cooldownReady;
        if (settings.selectedGroups.contains(id)) settings.selectedGroups.remove(id);
        else if (settings.selectedGroups.size() < CooldownReadySettings.MAX_GROUPS) settings.selectedGroups.add(id);
        else { message = tr("Можно выбрать не более 128 групп.", "You can select up to 128 groups."); return; }
        message = ""; source = null; BloodHelperClient.saveConfig();
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        return search.mouseClicked(event, doubled) || super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) { return search.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) { return search.mouseReleased(event) || super.panelMouseReleased(event); }
    @Override public boolean keyPressed(KeyEvent event) { return search.keyPressed(event) || super.keyPressed(event); }
    @Override public boolean charTyped(CharacterEvent event) { return search.charTyped(event) || super.charTyped(event); }
}
