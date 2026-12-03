package ru.bloodhelper.client.modules;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.music.LocalMusicController;
import ru.bloodhelper.client.music.LocalMusicLibrary;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Explicit local file import, names and content-verified repair; original files are never modified. */
public final class LocalMusicScreen extends ModuleDetailScreen {
    private final LocalMusicController music = BloodHelperClient.media().localMusic();
    private final GuiTextField path = new GuiTextField(0, 0, 100, 24, "");
    private final GuiTextField title = new GuiTextField(0, 0, 100, 24, "");
    private String selected = "", inputError = "";
    private int listTop, listBottom;
    public LocalMusicScreen(Screen parent) {
        super(parent, tr("Моя музыка", "My music"));
        path.setMaxLength(4096); path.setTextSize(11); title.setMaxLength(120); title.setTextSize(11);
        path.setHint(tr("Путь к файлу или папке · можно перетащить файлы в окно", "File or folder path · files can be dropped into the window"));
        title.setHint(tr("Название трека", "Track name"));
    }
    @Override protected int preferredPanelWidth() { return 740; }
    @Override protected int preferredPanelHeight() { return 500; }
    @Override protected void renderPanel(GuiGraphics g, int mx, int my, float delta) {
        frame(g, tr("Моя музыка", "My music"), mx, my);
        int x = left + 14, w = panelWidth - 28, third = (w - 12) / 3;
        button(g, x, bodyTop, third, tr("Добавить файлы", "Add files"), mx, my,
                () -> music.choose(false, true, music::importPaths));
        button(g, x + third + 6, bodyTop, third, tr("Добавить папку", "Add folder"), mx, my,
                () -> music.choose(true, false, music::importPaths));
        button(g, x + (third + 6) * 2, bodyTop, third, tr("Найти в новой папке", "Relink folder"), mx, my,
                () -> music.choose(true, false, files -> music.relinkFolder(files.getFirst())));
        int py = bodyTop + 29, pw = Math.max(1, w - 194);
        field(g, path, x, py, pw, mx, my, delta);
        button(g, x + pw + 6, py + 1, 90, tr("Добавить путь", "Import path"), mx, my, this::importPath);
        button(g, x + pw + 102, py + 1, 92, tr("Найти по пути", "Relink path"), mx, my, this::repairPath);
        listTop = bodyTop + 66; listBottom = bodyBottom - 94;
        int savedTop = bodyTop, savedBottom = bodyBottom; bodyTop = listTop; bodyBottom = listBottom;
        var tracks = music.library().tracks(); scrollbar(g, tracks.size() * 37);
        g.enableScissor(x, listTop, x + w, listBottom);
        if (tracks.isEmpty()) {
            text(g, music.busy() ? tr("Загружаем библиотеку…", "Loading library…")
                    : tr("Добавь MP3, WAV или OGG. Рядом с треком можно положить .lrc.", "Add MP3, WAV or OGG. An adjacent .lrc file supplies lyrics."), x + 8, listTop + 17, MUTED);
        }
        for (int index = 0; index < tracks.size(); index++) {
            var track = tracks.get(index); int y = listTop + index * 37 - scroll;
            if (y + 33 <= listTop || y >= listBottom) continue;
            UiDraw.rounded(g, x, y, w - 4, 33, 6, ThemeColors.surface(track.id().equals(selected) ? 0xFF46343F : 0xFF26262E));
            String label = (track.favorite() ? "♥  " : "") + track.title();
            text(g, CustomFont.medium().ellipsize(label, 11, Math.max(1, w - 114)), x + 8, y + 4, TEXT);
            String detail = music.missing(track.id()) ? tr("Файл перемещён — восстанови ссылку", "File moved — relink it") : track.file().getFileName().toString();
            CustomFont.regular().draw(g, CustomFont.regular().ellipsize(detail, 9, Math.max(1, w - 114)), x + 8, y + 20, 9,
                    music.missing(track.id()) ? 0xFFE4AA85 : MUTED);
            if (y >= listTop && y + 33 <= listBottom) {
                actions.add(new Action(x, y, Math.max(1, w - 98), 33, () -> select(track)));
                button(g, x + w - 89, y + 6, 80, tr("Играть", "Play"), mx, my, () -> play(track));
            }
        }
        g.disableScissor(); bodyTop = savedTop; bodyBottom = savedBottom;
        var track = music.library().find(selected);
        int details = listBottom + 10;
        if (track == null) text(g, tr("Выбери трек, чтобы изменить название или восстановить ссылку.", "Select a track to change its name or restore its file link."), x, details + 7, MUTED);
        else {
            field(g, title, x, details, Math.max(1, w - 100), mx, my, delta);
            button(g, x + w - 94, details + 1, 94, tr("Сохранить имя", "Save name"), mx, my, this::rename);
            button(g, x, details + 33, Math.max(1, (w - 12) / 2), tr("Указать файл заново", "Relink this file"), mx, my,
                    () -> music.choose(false, false, files -> music.relink(track.id(), files.getFirst())));
            button(g, x + (w - 12) / 2 + 12, details + 33, Math.max(1, (w - 12) / 2), tr("Убрать из библиотеки", "Remove from library"), mx, my,
                    () -> { music.remove(track.id()); selected = ""; });
        }
        String notice = !inputError.isEmpty() ? inputError : !music.player().error().isEmpty() ? music.player().error() : music.notice();
        footer(g, music.busy() ? tr("Обрабатываем файлы…", "Processing files…") : !notice.isEmpty() ? localizedNotice(notice)
                : tracks.size() + " / " + LocalMusicLibrary.MAX_TRACKS + tr(" треков · файлы остаются на твоём компьютере", " tracks · files stay on your computer"));
    }
    private static String localizedNotice(String notice) {
        return switch (notice) {
            case "Saved" -> tr("Название сохранено", "Name saved");
            case "Removed from library; file kept" -> tr("Убрано из библиотеки. Сам файл сохранён.", "Removed from library; file kept");
            case "Link restored" -> tr("Ссылка на файл восстановлена", "File link restored");
            case "Enter a track name" -> tr("Введи название трека", "Enter a track name");
            case "Track no longer exists" -> tr("Сначала выбери трек в списке", "Select a track first");
            case "Audio output is unavailable" -> tr("Аудиоустройство недоступно. Проверь выбранный вывод звука.", "Audio output is unavailable. Check your output device.");
            case "Unsupported or damaged audio file" -> tr("Файл повреждён или его аудиоформат не поддерживается", "Unsupported or damaged audio file");
            case "Could not read or play this file" -> tr("Не удалось прочитать или воспроизвести файл", "Could not read or play this file");
            case "Selected file does not match the original track" -> tr("Выбран другой трек. Найди исходный файл после перемещения.", "This is a different track. Locate the moved original file.");
            case "File chooser unavailable; paste a file or folder path" -> tr("Выбор файлов недоступен — вставь путь в поле", "File chooser unavailable; paste a file or folder path");
            case "Music library could not be read; existing file was preserved" -> tr("Библиотека повреждена. Исходный файл сохранён без изменений.", "Music library could not be read; existing file was preserved");
            default -> notice.replace(" · skipped: ", tr(" · пропущено: ", " · skipped: "))
                    .replace("Restored: ", tr("Восстановлено: ", "Restored: ")).replace(" · missing: ", tr(" · не найдено: ", " · missing: "));
        };
    }
    private static void field(GuiGraphics g, GuiTextField field, int x, int y, int width, int mx, int my, float delta) {
        field.setX(x + 7); field.setY(y); field.setWidth(Math.max(1, width - 14)); field.setHeight(24);
        UiDraw.rounded(g, x, y, width, 24, 5, ThemeColors.surface(0xFF202027)); field.render(g, mx, my, delta);
    }
    private void select(LocalMusicLibrary.Track track) { selected = track.id(); title.setValue(track.title()); title.setFocused(false); inputError = ""; }
    private Path enteredPath() {
        String value = path.getValue().strip();
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() > 1) value = value.substring(1, value.length() - 1);
        if (value.isBlank()) throw new IllegalArgumentException(tr("Укажи путь к файлу или папке", "Enter a file or folder path"));
        return Path.of(value).toAbsolutePath().normalize();
    }
    private void importPath() {
        try { inputError = ""; music.importPaths(List.of(enteredPath())); }
        catch (IllegalArgumentException invalid) { inputError = tr("Проверь путь к файлу или папке", "Check the file or folder path"); }
    }
    private void repairPath() {
        try { inputError = ""; Path file = enteredPath();
            String track = selected;
            // Classification happens on the library worker, so network/removable paths never block the GUI.
            music.run(() -> {
                if (java.nio.file.Files.isDirectory(file)) music.library().relinkFolder(file);
                else music.library().relink(track, file);
            });
        } catch (IllegalArgumentException invalid) { inputError = tr("Выбери трек и проверь путь", "Select a track and check the path"); }
    }
    private void rename() { if (!selected.isEmpty()) { inputError = ""; music.rename(selected, title.getValue()); } }
    private void play(LocalMusicLibrary.Track track) {
        if (music.missing(track.id())) { select(track); inputError = tr("Сначала восстанови ссылку на файл", "Relink this file first"); return; }
        var service = BloodHelperClient.media();
        BloodHelperClient.config().music.preferredSource = LocalMusicController.SOURCE;
        BloodHelperClient.config().music.enabled = true;
        ConfigStore.requestSave(); service.setPreferredSource(LocalMusicController.SOURCE); service.setEnabled(true);
        music.play(track.id()); minecraft.setScreen(new MusicPlayerScreen(this));
    }
    @Override public void onFilesDrop(List<Path> files) { inputError = ""; music.importPaths(files); }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        boolean pathHit = path.mouseClicked(event, doubled), titleHit = !selected.isEmpty() && title.mouseClicked(event, doubled);
        if (pathHit) title.setFocused(false); if (titleHit) path.setFocused(false);
        return pathHit || titleHit || super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        return path.mouseDragged(event, dx, dy) || title.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) { return path.mouseReleased(event) || title.mouseReleased(event) || super.panelMouseReleased(event); }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (title.isFocused()) rename(); else if (path.isFocused()) importPath(); return true;
        }
        return path.keyPressed(event) || title.keyPressed(event) || super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) { return path.charTyped(event) || title.charTyped(event) || super.charTyped(event); }
    @Override protected boolean panelMouseScrolled(double x, double y, double horizontal, double vertical) {
        if (y >= listTop && y < listBottom) { scroll = Math.clamp(scroll - (int)(vertical * 37), 0, maximumScroll); return true; }
        return false;
    }
}
