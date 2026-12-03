package ru.bloodhelper.client.modules;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Loading and directory scans occur only when this gallery is explicitly opened or refreshed. */
public final class DeathScreenshotGallery extends ModuleDetailScreen {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm:ss").withZone(ZoneId.systemDefault());
    private List<DeathScreenshotFiles.Entry> entries = List.of();
    private boolean loading, failed;
    private int generation;

    public DeathScreenshotGallery(Screen parent) { super(parent, tr("Скриншоты смерти", "Death Screenshots")); }
    @Override protected int preferredPanelWidth() { return 460; }
    @Override protected int preferredPanelHeight() { return listPanelHeight(80, loading || failed ? 0 : entries.size(), 42, 64); }
    @Override protected void init() { reload(); }
    @Override public void removed() { generation++; }

    private void reload() {
        int token = ++generation;
        loading = true; failed = false;
        var client = minecraft;
        var directory = client.gameDirectory.toPath();
        int limit = BloodHelperClient.config().deathScreenshot.galleryLimit;
        Util.ioPool().execute(() -> {
            List<DeathScreenshotFiles.Entry> found = List.of();
            boolean error = false;
            try { found = DeathScreenshotFiles.list(directory, limit); }
            catch (Exception ignored) { error = true; }
            var result = found;
            boolean didFail = error;
            client.execute(() -> {
                if (generation != token) return;
                entries = result; failed = didFail; loading = false; scroll = 0;
            });
        });
    }
    private void openFolder() {
        var directory = minecraft.gameDirectory.toPath();
        Util.ioPool().execute(() -> {
            try { org.lwjgl.sdl.SDLMisc.SDL_OpenURL(DeathScreenshotFiles.ensureDirectory(directory).toUri().toString()); }
            catch (Exception ignored) { minecraft.execute(() -> failed = true); }
        });
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        frame(g, tr("Скриншоты смерти", "Death Screenshots"), mouseX, mouseY);
        button(g, left + 14, top + 47, 104, tr("Обновить", "Refresh"), mouseX, mouseY, this::reload);
        button(g, left + 125, top + 47, 126, tr("Открыть папку", "Open folder"), mouseX, mouseY, this::openFolder);
        bodyTop = top + 80;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (loading || failed || entries.isEmpty()) {
                String message = loading ? tr("Загрузка галереи…", "Loading the gallery…")
                        : failed ? tr("Не удалось прочитать папку скриншотов.", "Could not read the screenshot folder.")
                        : tr("Скриншотов пока нет. Включи модуль: следующая смерть будет сохранена автоматически.",
                                "No screenshots yet. Enable the module to capture your next death automatically.");
                int y = bodyTop + 14;
                for (String line : wrap(message, panelWidth - 40)) { text(g, line, left + 20, y, MUTED); y += 16; }
                maximumScroll = 0;
            } else {
                for (int i = 0; i < entries.size(); i++) {
                    var entry = entries.get(i);
                    int y = bodyTop + i * 42 - scroll;
                    if (y + 36 < bodyTop || y > bodyBottom) continue;
                    UiDraw.rounded(g, left + 14, y, panelWidth - 28, 36, 6, ThemeColors.surface(0xFF25252B));
                    String name = DATE.format(entry.time());
                    CustomFont.medium().draw(g, CustomFont.medium().ellipsize(name, 11, Math.max(0, panelWidth - 136)),
                            left + 24, y + 12, 11, TEXT);
                    if (y >= bodyTop && y + 36 <= bodyBottom) button(g, left + panelWidth - 98, y + 7, 74,
                            tr("Открыть", "View"), mouseX, mouseY,
                            () -> DeathScreenshotModule.openScreenshot(this, entry.filename()));
                }
            }
        } finally { g.disableScissor(); }
        scrollbar(g, loading || entries.isEmpty() ? 0 : entries.size() * 42);
        footer(g, tr("Последние " + BloodHelperClient.config().deathScreenshot.galleryLimit + " · Файлы не удаляются автоматически",
                "Latest " + BloodHelperClient.config().deathScreenshot.galleryLimit + " · Files are never deleted automatically"));
    }
}
