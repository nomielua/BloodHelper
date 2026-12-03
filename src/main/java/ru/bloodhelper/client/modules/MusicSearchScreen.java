package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.music.*;
import java.util.List;
import static ru.bloodhelper.client.hud.HudStyle.tr;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

/** Search is submitted explicitly; typing, opening the screen and switching services never play music. */
public final class MusicSearchScreen extends ModuleDetailScreen {
    private final GuiTextField input = new GuiTextField(0, 0, 100, 26, "");
    private MusicSearchService service = new MusicSearchService();
    private MusicSearchResult retained, displayed;
    private byte[] retainedCover;
    private Provider provider;
    private final Artist artist;
    private final MusicArtistArtwork portrait = new MusicArtistArtwork();
    private MusicArtworkCache images = new MusicArtworkCache();
    private final java.util.Map<String, MusicArtistArtwork> thumbnails = new java.util.LinkedHashMap<>();
    private final ru.bloodhelper.client.hud.HudMotion motion = new ru.bloodhelper.client.hud.HudMotion();
    private long openedAt, resultsAt;
    private double paintedScroll;
    private float rowOpacity = 1;
    private boolean rowInteractive = true;
    private List<Artist> chooser = List.of();
    private int searchScroll;
    public MusicSearchScreen(Screen parent) {
        this(parent, null, null);
    }
    public MusicSearchScreen(Screen parent, Provider selectedProvider, Artist artist) {
        super(parent, tr("Поиск музыки", "Music search"));
        this.artist = artist;
        String selected = BloodHelperClient.config().music.preferredSource;
        provider = selectedProvider == null ? providerFor(selected.isEmpty() ? BloodHelperClient.media().sources().activeId() : selected) : selectedProvider;
        input.setMaxLength(120); input.setTextSize(12); input.setFocused(true);
        input.setResponder(value -> { resetScroll(); chooser = List.of(); service.reset(provider, value); if (cleanQuery(value).isEmpty()) service.search(provider, ""); });
        if (artist != null) service.searchArtist(provider, artist, 0); else service.search(provider, "");
    }
    @Override protected void init() {
        super.init(); openedAt = System.nanoTime();
        if (service == null) {
            service = new MusicSearchService(retained, retainedCover); images = new MusicArtworkCache();
            if (service.result().status() == Status.IDLE) submit();
        }
    }
    @Override protected double appearance(long now) {
        return BloodHelperClient.config().animations ? 1 - Math.pow(1 - Math.clamp((now - openedAt) / 240_000_000.0, 0, 1), 3) : 1;
    }
    @Override protected int preferredPanelWidth() { return 700; }
    @Override protected int preferredPanelHeight() { return 470; }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        rowOpacity = 1; rowInteractive = true;
        frame(g, artist == null ? tr("Поиск музыки", "Music search") : tr("Исполнитель", "Artist"), mx, my);
        int x = left + 16, available = Math.max(1, panelWidth - 32), tab = Math.max(1, (available - 8) / 2);
        var current = service.result();
        if (artist != null) {
            portrait.draw(g, service.artwork() != null ? service.artwork() : images.get(artist.cover()), artist.name(), x, bodyTop, 78);
            CustomFont.medium().draw(g, CustomFont.medium().ellipsize(artist.name(), 22, Math.max(1, available - 108)), x + 94, bodyTop + 9, 22, TEXT);
            text(g, provider == Provider.YANDEX ? tr("Яндекс Музыка", "Yandex Music") : "Spotify", x + 94, bodyTop + 41, MUTED);
            text(g, current.total() > 0 ? (provider == Provider.YANDEX ? tr("Песен: ", "Tracks: ") : tr("Найдено: ", "Found: ")) + current.total() : tr("Песни исполнителя", "Artist's songs"), x + 94, bodyTop + 60, MUTED);
            button(g, x + available - 90, bodyTop + 51, 90, tr("Обновить", "Refresh"), mx, my, this::submit);
            bodyTop += 92;
        } else {
        button(g, x, bodyTop, tab, (provider == Provider.YANDEX ? "✓  " : "") + tr("Яндекс Музыка", "Yandex Music"), mx, my, () -> choose(Provider.YANDEX));
        button(g, x + tab + 8, bodyTop, tab, (provider == Provider.SPOTIFY ? "✓  " : "") + "Spotify", mx, my, () -> choose(Provider.SPOTIFY));
        int y = bodyTop + 32, actionWidth = Math.min(80, available / 3);
        UiDraw.rounded(g, x, y, Math.max(1, available - actionWidth - 8), 29, 7, ThemeColors.surface(0xFF27272E));
        UiIcons.draw(g, "search", x + 8, y + 7, 15, MUTED);
        input.setX(x + 30); input.setY(y + 1); input.setWidth(Math.max(1, available - actionWidth - 48)); input.setHeight(27);
        input.setHint(tr("Название трека или исполнитель", "Track title or artist")); input.render(g, mx, my, delta);
        button(g, x + available - actionWidth, y + 4, actionWidth, tr("Найти", "Search"), mx, my, this::submit);
        bodyTop = y + 42;
        if (current.chart()) {
            text(g, provider == Provider.YANDEX ? tr("Чарт Яндекс Музыки · Топ-100", "Yandex Music chart · Top 100")
                    : tr("Spotify · Мировой чарт недели · Топ-50", "Spotify · Global weekly chart · Top 50"), x + 4, bodyTop, MUTED);
            bodyTop += 22;
        }
        }
        if (provider == Provider.YANDEX && current.status() == Status.BACKGROUND_SETUP) {
            String explanation = tr("Подключение перезапустит Яндекс Музыку. После этого приложение можно оставить свёрнутым.",
                    "Connecting restarts Yandex Music once. Afterward you can leave the app minimized.");
            for (String line : CustomFont.regular().wrap(explanation, 11, Math.max(1, available - 8))) {
                text(g, line, x + 4, bodyTop, MUTED); bodyTop += 16;
            }
            button(g, x + 4, bodyTop + 4, Math.min(180, available - 8), tr("Подключить Яндекс", "Connect Yandex"), mx, my, () -> service.connectYandex(current));
            bodyTop += 36;
        }
        if (artist != null && current.total() > 20 && provider == Provider.YANDEX) {
            int py = bodyBottom - 23;
            if (current.page() > 0) button(g, x, py, 90, tr("Предыдущие", "Previous"), mx, my, () -> page(current.page() - 1));
            if ((current.page() + 1) * 20 < current.total()) button(g, x + available - 90, py, 90, tr("Следующие", "Next"), mx, my, () -> page(current.page() + 1));
            text(g, (current.page() + 1) + " / " + ((current.total() + 19) / 20), x + available / 2 - 20, py + 5, MUTED);
            bodyBottom -= 30;
        }
        if (!chooser.isEmpty()) {
            button(g, x, bodyTop, 100, tr("К результатам", "To results"), mx, my, this::closeChooser);
            bodyTop += 36;
            scrollbar(g, chooser.size() * 32);
            paintedScroll = motion.value("chooser-scroll", scroll, System.nanoTime(), BloodHelperClient.config().animations, 210);
            int cy = bodyTop - (int)Math.round(paintedScroll);
            g.enableScissor(x, bodyTop, x + available, bodyBottom);
            for (Artist person : chooser) {
                if (cy + 21 > bodyTop && cy < bodyBottom) {
                    rowInteractive = cy >= bodyTop && cy + 21 <= bodyBottom;
                    thumbnail(g, person.cover(), person.name(), x, cy - 2, 26);
                    button(g, x + 34, cy, available - 34, person.name() + "  ›", mx, my, () -> preview(person));
                }
                cy += 32;
            }
            g.disableScissor(); rowInteractive = true;
            footer(g, tr("Выбери исполнителя, чтобы посмотреть его песни", "Choose an artist to see their songs"));
            return;
        }
        long now = System.nanoTime();
        if (current != displayed) { displayed = current; resultsAt = now; }
        scrollbar(g, current.tracks().size() * 53);
        paintedScroll = motion.value("scroll", scroll, now, BloodHelperClient.config().animations, 210);
        g.enableScissor(x, bodyTop, x + available, bodyBottom);
        try {
            if (current.tracks().isEmpty()) {
                int lineY = bodyTop + 20;
                for (String line : CustomFont.regular().wrap(message(current.status()), 12, Math.max(1, available - 24))) {
                    CustomFont.regular().draw(g, line, x + 12, lineY, 12, MUTED); lineY += 19;
                }
            }
            int row = 0;
            for (var track : current.tracks()) {
                double fade = BloodHelperClient.config().animations ? Math.clamp((now - resultsAt - Math.min(row, 5) * 20_000_000L) / 200_000_000.0, 0, 1) : 1;
                fade = 1 - Math.pow(1 - fade, 3); rowOpacity = (float)fade;
                int ry = bodyTop + row++ * 53 - (int)Math.round(paintedScroll) + (int)Math.round((1 - fade) * 8);
                if (ry + 48 <= bodyTop || ry >= bodyBottom) continue;
                rowInteractive = ry >= bodyTop && ry + 48 <= bodyBottom;
                UiDraw.rounded(g, x, ry, available, 48, 7, UiDraw.alpha(ThemeColors.surface(0xFF24242B), (int)(255 * fade)));
                int artX = x + (current.chart() ? 31 : 7), labelX = artX + 44;
                if (current.chart()) text(g, String.valueOf(row), x + 8, ry + 18, MUTED);
                thumbnail(g, track.cover(), track.title(), artX, ry + 5, 38);
                int labelWidth = Math.max(1, available - 145 - (labelX - x));
                CustomFont.medium().draw(g, CustomFont.medium().ellipsize(track.title(), 12, labelWidth), labelX, ry + 8, 12, UiDraw.alpha(TEXT, (int)(255 * fade)));
                boolean canPreview = artist == null && !track.artists().isEmpty();
                var artistArea = new Action(labelX, ry + 25, labelWidth, 20, () -> {
                    if (current != service.result()) return;
                    if (track.artists().size() == 1) preview(track.artists().getFirst());
                    else { searchScroll = scroll; chooser = track.artists(); resetScroll(); }
                });
                double hovered = motion.value("artist-" + track.id(), canPreview && artistArea.contains(mx, my) ? 1 : 0, now, BloodHelperClient.config().animations, 150);
                text(g, CustomFont.regular().ellipsize(track.artist() + (canPreview ? "  ›" : ""), 11, labelWidth), labelX, ry + 28,
                        UiDraw.alpha(UiDraw.blend(MUTED, ThemeColors.accent(), hovered), (int)(255 * fade)));
                if (canPreview && fade > .95 && rowInteractive) actions.add(artistArea);
                text(g, time(track.durationMs()), x + available - 134, ry + 18, UiDraw.alpha(MUTED, (int)(255 * fade)));
                if (track.available() && current.status() != Status.OPENING && current.status() != Status.CONNECTING) button(g, x + available - 86, ry + 14, 76,
                        tr("Играть", "Play"), mx, my, () -> service.open(current, track));
                else text(g, current.status() == Status.OPENING || current.status() == Status.CONNECTING ? "…" : tr("Недоступен", "Unavailable"), x + available - 82, ry + 18, MUTED);
            }
        } finally { g.disableScissor(); }
        rowOpacity = 1; rowInteractive = true;
        // frame() restores bodyBottom on the next frame; the footer remains at its original position.
        bodyBottom = top + panelHeight - 26;
        String hint = current.status() == Status.READY || current.status() == Status.IDLE || current.status() == Status.EMPTY
                ? artist != null ? (provider == Provider.YANDEX ? tr("Песни исполнителя · «Играть» — запустить трек", "Artist's songs · Play a track")
                    : tr("Песни исполнителя · «Играть» — запустить трек в Spotify", "Artist's songs · Play a track in Spotify"))
                    : provider == Provider.YANDEX ? tr("Enter — поиск · Пустая строка — чарт · Нажми на автора, чтобы открыть его песни", "Enter to search · Empty search shows charts · Click an artist for their songs")
                    : tr("Открой Spotify и войди в аккаунт · Enter — поиск", "Open Spotify and sign in · Enter to search") : message(current.status());
        footer(g, hint);
    }
    private void thumbnail(GuiGraphicsExtractor g, String url, String name, int x, int y, int size) {
        String key = url.isEmpty() ? "fallback:" + name : url;
        if (!thumbnails.containsKey(key) && thumbnails.size() >= 32) {
            var oldest = thumbnails.keySet().iterator().next(); thumbnails.remove(oldest).close();
        }
        thumbnails.computeIfAbsent(key, ignored -> new MusicArtistArtwork()).draw(g, images.get(url), name, x, y, size);
    }
    @Override protected void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int mx, int my, Runnable callback) {
        var action = new Action(x, y, w, 21, callback);
        if (rowOpacity > .95f && rowInteractive) actions.add(action);
        double hover = motion.value("button-" + label + "-" + x + "-" + y, action.contains(mx, my) ? 1 : 0, System.nanoTime(), BloodHelperClient.config().animations, 150);
        int alpha = (int)(255 * rowOpacity);
        UiDraw.rounded(g, x, y, w, 21, 6, UiDraw.alpha(UiDraw.blend(ThemeColors.surface(0xFF33333A), ThemeColors.surface(0xFF51454B), hover), alpha));
        UiDraw.outline(g, x, y, w, 21, 6, UiDraw.alpha(UiDraw.blend(ThemeColors.surface(0xFF55555F), ThemeColors.accent(), hover), alpha));
        var font = CustomFont.medium(); String text = font.ellipsize(label, 10, Math.max(0, w - 10));
        font.draw(g, text, x + (w - font.width(text, 10)) / 2, y + 5, 10, UiDraw.alpha(TEXT, alpha));
    }
    private void resetScroll() { scroll = 0; paintedScroll = 0; motion.reset(); }
    private void closeChooser() { chooser = List.of(); scroll = searchScroll; paintedScroll = scroll; motion.reset(); resultsAt = System.nanoTime(); }
    private void page(int page) { resetScroll(); service.searchArtist(provider, artist, page); }
    private void preview(Artist person) { minecraft.gui.setScreen(new MusicSearchScreen(this, provider, person)); }
    private void choose(Provider next) { if (provider != next) { provider = next; resetScroll(); chooser = List.of(); service.reset(provider, input.getValue()); if (cleanQuery(input.getValue()).isEmpty()) service.search(provider, ""); } }
    private void submit() { resetScroll(); chooser = List.of(); if (artist == null) service.search(provider, input.getValue()); else service.searchArtist(provider, artist, service.result().page()); }
    private String message(Status status) {
        return switch (status) {
            case IDLE -> tr("Введи название песни или исполнителя и нажми Enter.", "Enter a song title or artist and press Enter.");
            case LOADING -> tr("Ищем треки…", "Searching for tracks…");
            case EMPTY -> tr("Ничего не найдено. Попробуй другое название.", "No tracks found. Try a different search.");
            case NETWORK -> tr("Не удалось выполнить поиск. Проверь соединение и повтори.", "Search failed. Check your connection and retry.");
            case RATE_LIMITED -> tr("Сервис просит подождать. Повтори поиск немного позже.", "Too many requests. Try again shortly.");
            case OPEN_PLAYER -> tr("Открой музыкальное приложение и войди в аккаунт.", "Open the music app and sign in.");
            case SIGN_IN -> tr("Войди в аккаунт в приложении Spotify, затем повтори поиск.", "Sign in to the Spotify app, then search again.");
            case UNSUPPORTED -> tr("Управление музыкальными приложениями доступно в Windows.", "Music application controls require Windows.");
            case STALE -> tr("Плеер изменился. Нажми «Играть» ещё раз.", "The player changed. Press Play again.");
            case OPENING -> tr("Включаем трек…", "Starting track…");
            case OPENED -> tr("Продолжи в Яндекс Музыке. Если приложение не установлено, откроется сайт.", "Continue in Yandex Music. The website opens if the app is not installed.");
            case REQUESTED -> tr("Команда отправлена. Запуск пока не подтверждён.", "Command sent. Playback is not confirmed yet.");
            case PLAYING -> tr("Играет в фоне. Можно закрыть поиск.", "Playing in the background. You can close search.");
            case BACKGROUND_SETUP -> tr("Подключи Яндекс для управления в фоне.", "Connect Yandex for background playback.");
            case CONNECTING -> tr("Подключаем Яндекс Музыку…", "Connecting Yandex Music…");
            case BACKGROUND_READY -> tr("Подключено. Яндекс можно оставить свёрнутым.", "Connected. Yandex can stay minimized.");
            case BACKGROUND_UNAVAILABLE -> tr("Яндекс не подтвердил запуск. Проверь доступность песни и повтори.", "Yandex did not confirm playback. Check track availability and retry.");
            case UNAVAILABLE -> tr("Не удалось получить доступ к поиску плеера. Открой его окно и повтори.", "Player search is unavailable. Open its window and retry.");
            default -> "";
        };
    }
    private static String time(long ms) { long seconds = ms / 1000; return ms <= 0 ? "—:—" : seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60); }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) { return artist == null && chooser.isEmpty() && input.mouseClicked(event, doubled) || super.panelMouseClicked(event, doubled); }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) { return input.mouseDragged(event, dx, dy) || super.panelMouseDragged(event, dx, dy); }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) { return input.mouseReleased(event) || super.panelMouseReleased(event); }
    @Override public boolean keyPressed(KeyEvent event) {
        if (artist != null) return super.keyPressed(event);
        if (!chooser.isEmpty()) return super.keyPressed(event);
        if (input.isFocused() && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) { submit(); return true; }
        return input.keyPressed(event) || super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) { return artist == null && chooser.isEmpty() && input.charTyped(event) || super.charTyped(event); }
    @Override public void onClose() { if (!chooser.isEmpty()) closeChooser(); else super.onClose(); }
    @Override public void removed() {
        if (service != null) { retained = service.result(); retainedCover = service.artwork(); service.close(); service = null; }
        portrait.close(); thumbnails.values().forEach(MusicArtistArtwork::close); thumbnails.clear(); images.close(); super.removed();
    }
}
