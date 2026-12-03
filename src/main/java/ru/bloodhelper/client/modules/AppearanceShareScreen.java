package ru.bloodhelper.client.modules;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.*;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.hud.MusicWidget;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Visual-only file sharing with a detached candidate and an explicit apply step. */
public final class AppearanceShareScreen extends ModuleDetailScreen {
    private List<Path> files = List.of();
    private AppearancePreset selected, previous;
    private ClientConfig candidate;
    private com.google.gson.JsonObject candidateJson;
    private static final Gson GSON = new Gson();
    private void candidate(ClientConfig value) { candidate = value; candidateJson = GSON.toJsonTree(value).getAsJsonObject(); }
    private String name = "", notice = "";
    private boolean combat;
    public AppearanceShareScreen(Screen parent) {
        super(parent, tr("Обмен оформлением", "Share appearance"));
        candidate(AppearancePreset.capture(BloodHelperClient.config()).preview(BloodHelperClient.config()));
        refresh();
    }
    @Override protected int preferredPanelWidth() { return 680; }
    @Override protected int preferredPanelHeight() { return 430; }
    private void refresh() {
        try { files = ConfigStore.appearances(); }
        catch (IOException failure) { notice = tr("Не удалось открыть папку оформлений", "Could not open the appearance folder"); }
    }
    @Override public void onFilesDrop(List<Path> paths) {
        if (paths.size() != 1) { notice = tr("Перетащи один файл оформления .json", "Drop one appearance .json file"); return; }
        preview(paths.getFirst());
    }
    private void preview(Path path) {
        try {
            AppearancePreset preset = AppearancePreset.read(path);
            ClientConfig next = preset.preview(BloodHelperClient.config());
            selected = preset; candidate(next); name = path.getFileName().toString(); notice = "";
        } catch (IOException | RuntimeException failure) {
            selected = null;
            notice = tr("Не удалось прочитать оформление: нужен файл BloodHelper до 256 КБ", "Invalid BloodHelper appearance file (maximum 256 KB)");
        }
    }
    private void export() {
        try {
            Path file = ConfigStore.exportAppearance(); refresh();
            notice = tr("Сохранено: ", "Saved: ") + file.getFileName();
        } catch (IOException | RuntimeException failure) { notice = tr("Не удалось сохранить файл", "Could not save the file"); }
    }
    private void apply() {
        if (selected == null) return;
        previous = AppearancePreset.capture(BloodHelperClient.config());
        ConfigStore.applyAppearance(selected); MusicWidget.resetMotion(); ChatTools.refreshTimestampColors();
        selected = null; notice = tr("Оформление применено", "Appearance applied");
    }
    private void undo() {
        if (previous == null) return;
        ConfigStore.applyAppearance(previous); MusicWidget.resetMotion(); ChatTools.refreshTimestampColors();
        previous = null; selected = null;
        candidate(AppearancePreset.capture(BloodHelperClient.config()).preview(BloodHelperClient.config()));
        name = ""; notice = tr("Предыдущее оформление восстановлено", "Previous appearance restored");
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Обмен оформлением", "Share appearance"), mx, my);
        int column = Math.min(216, panelWidth / 3), gap = 14;
        int right = left + column + gap, rw = panelWidth - column - 2 * gap;
        button(g, left + 14, bodyTop, column - 14, tr("Экспортировать текущее", "Export current appearance"), mx, my, this::export);
        button(g, right, bodyTop, (rw - 8) / 2, tr("Открыть папку", "Open folder"), mx, my, () -> {
            try { com.mojang.blaze3d.Blaze3D.openPath(ConfigStore.appearanceDirectory()); }
            catch (IOException failure) { notice = tr("Не удалось открыть папку", "Could not open folder"); }
        });
        button(g, right + (rw + 8) / 2, bodyTop, (rw - 8) / 2, tr("Обновить список", "Refresh files"), mx, my, this::refresh);
        int savedTop = bodyTop, savedBottom = bodyBottom;
        bodyTop += 38; bodyBottom -= 36;
        int y = bodyTop;
        text(g, tr("Файлы оформления", "Appearance files"), left + 14, y, MUTED);
        y += 20;
        maximumScroll = Math.max(0, files.size() * 29 - Math.max(1, bodyBottom - y));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, y, right - 8, bodyBottom);
        int rowY = y - scroll;
        for (Path file : files) {
            if (rowY >= y && rowY + 21 <= bodyBottom) {
                Path target = file;
                button(g, left + 14, rowY, column - 14, file.getFileName().toString(), mx, my, () -> preview(target));
            }
            rowY += 29;
        }
        if (files.isEmpty()) text(g, tr("Пока нет файлов", "No files yet"), left + 14, y + 5, MUTED);
        g.disableScissor();
        String previewName = name.isEmpty() ? tr("Текущее оформление", "Current appearance") : name;
        text(g, CustomFont.regular().ellipsize(previewName, 11, rw), right, bodyTop, TEXT);
        drawPreview(g, right, bodyTop + 20, rw, Math.max(50, bodyBottom - bodyTop - 50));
        button(g, right, bodyBottom - 21, Math.min(150, rw), combat ? tr("HUD: в бою", "HUD: combat") : tr("HUD: обычный", "HUD: normal"),
                mx, my, () -> combat = !combat);
        bodyTop = savedTop; bodyBottom = savedBottom;
        if (selected != null) button(g, right + Math.max(0, rw - 146), bodyBottom - 22, Math.min(rw, 146), tr("Применить", "Apply"), mx, my, this::apply);
        if (previous != null) button(g, left + 14, bodyBottom - 22, column - 14, tr("Вернуть предыдущее", "Restore previous"), mx, my, this::undo);
        footer(g, notice.isEmpty() ? tr("Перетащи файл .json сюда или положи его в папку оформлений", "Drop a .json file here or put it in the appearance folder") : notice);
    }
    private void drawPreview(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        boolean light = "LIGHT".equals(candidate.themeMode);
        int fg = light ? 0xFF1B2430 : 0xFFF0F2F6, muted = light ? 0xFF434F5D : 0xFFBEC7D2;
        UiDraw.rounded(g, x, y, w, h, 8, light ? 0xFFB7C9D1 : 0xFF26313D);
        g.enableScissor(x, y, x + w, y + h);
        for (int stripe = 0; stripe < w; stripe += 24)
            g.fill(x + stripe, y, x + stripe + 10, y + h, light ? 0xFFACBFC8 : 0xFF202A35);
        int sampleWidth = Math.min(w - 20, 250), sampleX = x + (w - sampleWidth) / 2;
        if (candidate.background && candidate.hudDetails)
            LiquidGlass.surface(g, sampleX, y + 12, sampleWidth, 62, 12,
                    UiDraw.alpha(ThemeColors.surface(candidate.backgroundColor, candidate.accent, light), candidate.backgroundAlpha), candidate);
        UiDraw.rounded(g, sampleX + 10, y + 22, 26, 26, 6, candidate.accent);
        raw(g, "BloodHelper", sampleX + 46, y + 22, 12, fg);
        raw(g, tr("Предпросмотр оформления", "Appearance preview"), sampleX + 46, y + 40, 9, muted);
        UiDraw.rounded(g, sampleX + 12, y + 63, Math.max(1, sampleWidth - 24), 2, 1, muted);
        UiDraw.rounded(g, sampleX + 12, y + 63, Math.max(1, sampleWidth / 2 - 12), 2, 1, candidate.accent);
        int mapY = y + 92, mapH = h - 104;
        if (mapH > 35) {
            raw(g, tr("Схема расположения HUD", "HUD placement map"), x + 10, y + 80, 9, muted);
            UiDraw.outline(g, x + 10, mapY, w - 20, mapH, 4, muted);
            var config = candidateJson;
            for (String id : AppearancePreset.WIDGETS) {
                var part = AppearancePreset.previewWidget(config, id, combat);
                if (part == null) continue;
                var position = part.getAsJsonObject("position");
                int pw = (int)Math.clamp(44 * position.get("scale").getAsDouble(), 18, Math.max(18, (w - 20) / 2)), ph = 12;
                double px = position.get("x").getAsDouble() * (w - 20), py = position.get("y").getAsDouble() * mapH;
                String align = part.has("alignment") ? part.get("alignment").getAsString() : "CENTER";
                px -= "CENTER".equals(align) ? pw / 2. : "RIGHT".equals(align) ? pw : 0;
                if (part.has("bottom") && part.get("bottom").getAsBoolean()) py = mapH - py - ph;
                int bx = x + 10 + (int)Math.clamp(px, 0, Math.max(0, w - 20 - pw));
                int by = mapY + (int)Math.clamp(py, 0, Math.max(0, mapH - ph));
                UiDraw.rounded(g, bx, by, pw, ph, 3, 0xE0121720);
                UiDraw.outline(g, bx, by, pw, ph, 3, candidate.accent);
                raw(g, CustomFont.regular().ellipsize(widgetName(id), 7, pw - 4), bx + 2, by + 2, 7, 0xFFF1F3F6);
            }
        }
        g.disableScissor();
    }
    private static String widgetName(String id) {
        return switch (id) {
            case "cooldowns" -> tr("КД", "CD"); case "pvp" -> "PvP"; case "music" -> tr("Музыка", "Music");
            case "armor" -> tr("Броня", "Armor"); case "itemCounter" -> tr("Предметы", "Items");
            case "notifications" -> tr("Увед.", "Alerts"); case "performance" -> "FPS";
            case "session" -> tr("Сессия", "Session"); case "effects" -> tr("Эффекты", "Effects");
            case "waypoints" -> tr("Метки", "Marks"); default -> "WM";
        };
    }
    private static void raw(GuiGraphicsExtractor g, String text, float x, float y, float size, int color) {
        CustomFont.regular().drawRaw(g, text, x, y, size, color);
    }
}
