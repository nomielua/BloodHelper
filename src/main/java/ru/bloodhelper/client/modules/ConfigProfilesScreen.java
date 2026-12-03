package ru.bloodhelper.client.modules;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.hud.MusicWidget;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** A local library of independent configs; importing never switches the active config. */
public final class ConfigProfilesScreen extends ModuleDetailScreen {
    private List<String> profiles = List.of();
    private final GuiTextField name = new GuiTextField(0, 0, 100, 24, "");
    private String selected = "", notice = "", deleteCandidate = "";
    private long deleteUntil;
    public ConfigProfilesScreen(Screen parent) {
        super(parent, tr("Конфиги", "Configs"));
        name.setMaxLength(40); name.setTextSize(11);
        selected = ConfigStore.activeProfile(); refresh();
        name.setValue(selected);
    }
    @Override protected int preferredPanelWidth() { return 720; }
    @Override protected int preferredPanelHeight() { return 440; }
    private void refresh() {
        profiles = ConfigStore.profiles();
        if (!profiles.contains(selected)) selected = profiles.isEmpty() ? "" : profiles.getFirst();
    }
    private void select(String value) {
        selected = value; name.setValue(value); name.setFocused(false); deleteCandidate = ""; notice = "";
    }
    @Override public void onFilesDrop(List<Path> paths) { importFiles(paths); }
    private void importFiles(List<Path> files) {
        if (files.size() > 64) { notice = tr("За раз можно добавить до 64 файлов", "Add up to 64 files at once"); return; }
        int imported = 0, failed = 0;
        String firstFailure = "";
        for (Path file : files) {
            try { selected = ConfigStore.importProfile(file); imported++; }
            catch (IOException | RuntimeException error) {
                failed++;
                if (firstFailure.isEmpty()) firstFailure = file.getFileName().toString();
            }
        }
        refresh(); name.setValue(selected);
        notice = files.isEmpty() ? tr("В config-imports пока нет файлов .json", "No .json files in config-imports yet")
                : tr("Добавлено: ", "Added: ") + imported + (failed == 0 ? "" : tr(" · Не прочитано: ", " · Failed: ") + failed + " (" + firstFailure + ")");
    }
    private void importFolder() {
        try { importFiles(ConfigStore.profileImportFiles()); }
        catch (IOException failure) { failed(failure); }
    }
    private void openFolder(boolean exports) {
        try { com.mojang.blaze3d.Blaze3D.openPath(exports ? ConfigStore.profileExportDirectory() : ConfigStore.profileImportDirectory()); }
        catch (IOException failure) { failed(failure); }
    }
    private void create() {
        try {
            ConfigStore.createProfile(name.getValue()); selected = ConfigStore.activeProfile(); refresh();
            name.setFocused(false); notice = tr("Создана копия текущих настроек: ", "Created a copy of current settings: ") + selected;
        } catch (IOException | RuntimeException failure) { failed(failure); }
    }
    private void rename() {
        if (selected.isEmpty()) return;
        try {
            ConfigStore.renameProfile(selected, name.getValue()); selected = name.getValue().strip(); refresh();
            notice = tr("Конфиг переименован", "Config renamed");
        } catch (IOException | RuntimeException failure) { failed(failure); }
    }
    private void activate() {
        if (selected.isEmpty()) return;
        try {
            ConfigStore.switchProfile(selected);
            BloodHelperClient.saveConfig(); MusicWidget.resetMotion(); ChatTools.refreshTimestampColors();
            refresh(); notice = tr("Активен: ", "Active: ") + selected;
        } catch (IOException | RuntimeException failure) { failed(failure); }
    }
    private void save() {
        try { ConfigStore.saveActiveProfile(); notice = tr("Текущий конфиг сохранён", "Active config saved"); }
        catch (IOException | RuntimeException failure) { failed(failure); }
    }
    private void export() {
        if (selected.isEmpty()) return;
        try {
            Path file = ConfigStore.exportProfile(selected);
            notice = tr("Экспорт: config-exports/", "Exported: config-exports/") + file.getFileName();
        } catch (IOException | RuntimeException failure) { failed(failure); }
    }
    private void delete() {
        if (selected.isEmpty()) return;
        if (!selected.equals(deleteCandidate) || System.currentTimeMillis() >= deleteUntil) {
            deleteCandidate = selected; deleteUntil = System.currentTimeMillis() + 5000;
            notice = tr("Нажми удалить ещё раз. Текущие настройки останутся.", "Click delete again. Current settings will stay."); return;
        }
        notice = ConfigStore.deleteProfile(selected) ? tr("Конфиг удалён", "Config deleted") : tr("Не удалось удалить конфиг", "Could not delete config");
        deleteCandidate = ""; refresh(); name.setValue(selected);
    }
    private void failed(Exception failure) {
        notice = failure instanceof FileAlreadyExistsException
                ? tr("Это название уже занято — выбери другое", "This name already exists — choose another")
                : failure instanceof IllegalArgumentException
                ? tr("Название: 1–40 букв, цифр, пробелов, _ или -", "Name: 1–40 letters, digits, spaces, _ or -")
                : tr("Не удалось выполнить действие. Проверь файл и доступ к папке.", "Action failed. Check the file and folder permissions.");
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Конфиги", "Configs"), mx, my);
        int col = Math.max(110, Math.min(246, panelWidth / 3)), x = left + col + 24, w = Math.max(90, panelWidth - col - 40);
        int half = Math.max(1, (w - 8) / 2), y = bodyTop;
        String active = ConfigStore.activeProfile();
        text(g, tr("Библиотека · ", "Library · ") + profiles.size(), left + 14, y + 3, TEXT);
        button(g, x, y, half, tr("Папка импорта", "Import folder"), mx, my, () -> openFolder(false));
        button(g, x + half + 8, y, half, tr("Импорт из папки", "Import folder files"), mx, my, this::importFolder);
        int listTop = y + 26;
        maximumScroll = Math.max(0, profiles.size() * 29 - Math.max(1, bodyBottom - listTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, listTop, left + col + 14, bodyBottom);
        try {
            int row = listTop - scroll;
            for (String profile : profiles) {
                if (row >= listTop && row + 21 <= bodyBottom) {
                    if (profile.equals(selected)) UiDraw.rounded(g, left + 11, row - 2, col + 4, 25, 6, ThemeColors.accent());
                    String label = (profile.equals(active) ? "● " : "") + profile;
                    button(g, left + 14, row, col - 2, label, mx, my, () -> select(profile));
                }
                row += 29;
            }
            if (profiles.isEmpty()) text(g, tr("Создай или импортируй", "Create or import one"), left + 14, listTop + 6, MUTED);
        } finally { g.disableScissor(); }
        y += 38;
        text(g, CustomFont.regular().ellipsize(tr("Активен: ", "Active: ") + (active.isEmpty() ? tr("без имени", "unnamed") : active), 11, w), x, y, TEXT);
        y += 24;
        text(g, tr("Название нового / выбранного конфига", "New / selected config name"), x, y, MUTED);
        y += 17;
        UiDraw.border(g, x, y, w, 27, 5, ThemeColors.surface(0xFF15151C), name.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF888898));
        name.setX(x + 7); name.setY(y + 1); name.setWidth(w - 14); name.setHeight(25); name.render(g, mx, my, delta);
        y += 36;
        button(g, x, y, half, tr("Создать из текущего", "Copy current settings"), mx, my, this::create);
        if (!selected.isEmpty()) button(g, x + half + 8, y, half, tr("Переименовать", "Rename selected"), mx, my, this::rename);
        y += 29;
        if (!selected.isEmpty()) button(g, x, y, half, selected.equals(active) ? tr("Уже активен", "Already active") : tr("Переключиться", "Switch to selected"), mx, my, this::activate);
        if (!active.isEmpty()) button(g, x + half + 8, y, half, tr("Сохранить активный", "Save active config"), mx, my, this::save);
        y += 29;
        if (!selected.isEmpty()) button(g, x, y, half, tr("Экспорт выбранного", "Export selected"), mx, my, this::export);
        button(g, x + half + 8, y, half, tr("Папка экспорта", "Export folder"), mx, my, () -> openFolder(true));
        y += 29;
        if (!selected.isEmpty()) button(g, x, y, half, selected.equals(deleteCandidate) && System.currentTimeMillis() < deleteUntil
                ? tr("Точно удалить?", "Confirm delete?") : tr("Удалить выбранный", "Delete selected"), mx, my, this::delete);
        button(g, x + half + 8, y, half, tr("Обновить список", "Refresh list"), mx, my, this::refresh);
        y += 33;
        for (String line : wrap(tr("При переключении изменения сохраняются. Личные метки, тексты команд и данные музыки остаются у тебя.",
                "Switching saves your edits. Personal waypoints, command texts and music data stay local."), w)) {
            if (y + 12 < bodyBottom) text(g, line, x, y, MUTED);
            y += 15;
        }
        footer(g, notice.isEmpty() ? tr("Перетащи несколько .json сюда · до 512 КБ каждый · импорт добавляет копии", "Drop .json files here · 512 KB each · importing adds copies") : notice);
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        name.setFocused(false);
        if (name.mouseClicked(event, doubled)) return true;
        return super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        return name.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        return name.mouseReleased(event) || super.panelMouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN && name.isFocused()) { create(); return true; }
        return name.keyPressed(event) || super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) { return name.charTyped(event) || super.charTyped(event); }
}
