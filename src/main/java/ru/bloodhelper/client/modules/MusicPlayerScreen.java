package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.hud.MusicWidget;
import ru.bloodhelper.client.hud.VolumeDrag;
import ru.bloodhelper.client.lyrics.LrcParser;
import ru.bloodhelper.client.lyrics.LyricLine;
import ru.bloodhelper.client.music.*;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Expanded player. Controls use the same guarded Windows bridge as the small Island. */
public final class MusicPlayerScreen extends ModuleDetailScreen {
    private record Rect(int x, int y, int width, int height) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
        double ratio(double mx) { return Math.clamp((mx - x) / Math.max(1, width), 0, 1); }
    }
    private record Cue(int index, int y, int height, List<String> lines) {}
    private final PlayerSeekState seek = new PlayerSeekState();
    private final VolumeDrag volume = new VolumeDrag();
    private Rect seekBar, volumeBar, lyricsArea;
    private List<LyricLine> cachedLines = List.of();
    private List<Cue> cues = List.of();
    private int cachedWidth, lyricsHeight;
    private double lyricScroll;
    private long frameNanos, manualScrollUntil;
    private String renderedTrack = "", renderedVolume = "", previousTrack = "";
    private boolean controlsAvailable;
    private String notice = "";
    private long noticeUntil;
    private long openedAt;
    private final ru.bloodhelper.client.lyrics.LyricTransition lyricTransition=new ru.bloodhelper.client.lyrics.LyricTransition();

    public MusicPlayerScreen(Screen parent) { super(parent, tr("Сейчас играет", "Now playing")); }
    @Override protected double appearance(long now) {
        if(openedAt==0)openedAt=now;
        if(!BloodHelperClient.config().animations)return 1;
        double t=Math.clamp((now-openedAt)/260_000_000.0,0,1);return 1-Math.pow(1-t,3);
    }
    @Override protected int preferredPanelWidth() { return 850; }
    @Override protected int preferredPanelHeight() { return 480; }
    @Override public void removed() { seek.cancel(); volume.cancel(); super.removed(); }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Сейчас играет", "Now playing"), mx, my);
        var service = BloodHelperClient.media();
        var sample = service.snapshot();
        long now = System.nanoTime();
        long position = seek.observe(sample, now);
        volume.retain(sample.volumeTargetToken());
        if (volume.active()) sendVolume(false);
        String identity=sample.trackToken()+"\u0000"+sample.title()+"\u0000"+sample.artist();
        if (!identity.equals(previousTrack)) {
            lyricScroll = 0; manualScrollUntil = 0; previousTrack = identity; noticeUntil = 0;
        }
        renderedTrack = sample.trackToken(); renderedVolume = sample.volumeTargetToken();
        controlsAvailable = sample.available();
        int column = Math.max(150, Math.min(280, panelWidth * 2 / 5));
        int lx = left + 18, lw = column - 32;
        int rx = left + column + 10, rw = panelWidth - column - 28;
        String selected = BloodHelperClient.config().music.preferredSource;
        String app = MediaSources.labelFor(selected.isEmpty() ? service.sources().activeId() : selected);
        button(g, lx, bodyTop, lw, (app.isEmpty() ? tr("Выбрать плеер", "Choose player") : app), mx, my,
                () -> minecraft.gui.setScreen(new MediaSourceScreen(this)));
        UiIcons.draw(g, "chevron", lx + lw - 17, bodyTop + 4, 13, MUTED);
        int coverSize = Math.max(36, Math.min(lw, bodyBottom - bodyTop - 189));
        MusicWidget.renderArtwork(g, lx + (lw - coverSize) / 2, bodyTop + 34, coverSize, sample);
        int titleY = bodyTop + 44 + coverSize;
        CustomFont.medium().draw(g, CustomFont.medium().ellipsize(sample.available() ? sample.title() : tr("Нет активного трека", "No active track"), 15, lw),
                lx, titleY, 15, TEXT);
        CustomFont.regular().draw(g, CustomFont.regular().ellipsize(sample.available() ? sample.artist() : tr("Запусти музыку в приложении", "Start music in your application"), 11, lw),
                lx, titleY + 23, 11, MUTED);
        int progressY = bodyBottom - 96;
        seekBar = new Rect(lx, progressY, lw, 14);
        boolean canSeek = sample.available() && sample.canSeek();
        double progress = sample.durationMs() > 0 ? Math.clamp(position / (double)sample.durationMs(), 0, 1) : 0;
        slider(g, seekBar, progress, canSeek);
        text(g, sample.available() ? time(position) : "—:—", lx, progressY + 19, MUTED);
        String duration = sample.available() ? time(sample.durationMs()) : "—:—";
        text(g, duration, lx + lw - (int)CustomFont.regular().width(duration, 11), progressY + 19, MUTED);
        int cy = bodyBottom - 61, center = lx + lw / 2;
        iconButton(g, center - 75, cy, 36, "previous", controlsAvailable, false, mx, my, () -> transport("previous"));
        iconButton(g, center - 28, cy - 3, 48, sample.playing() ? "pause" : "play", controlsAvailable, true, mx, my, () -> transport("toggle"));
        iconButton(g, center + 31, cy, 36, "next", controlsAvailable, false, mx, my, () -> transport("next"));
        var favorite = sample.favorite();
        boolean pending = service.favoritePending();
        iconButton(g, rx, bodyTop, 28, "heart", favorite.available() && !pending, favorite.saved(), mx, my, () -> {
            if (renderedTrack.equals(service.snapshot().trackToken()) && favorite.canAdd()) service.addFavorite(renderedTrack);
        });
        String favoriteText = favorite.saved() ? tr("В избранном", "In favorites") : pending ? tr("Добавляем…", "Adding…")
                : favorite.status().equals("not_confirmed") ? tr("Сохранение не подтверждено", "Save not confirmed")
                : favorite.canAdd() ? tr("В избранное", "Add to favorites")
                : favorite.status().equals("unsupported") ? tr("Плеер не поддерживает избранное", "Player favorites unsupported")
                : tr("Открой окно плеера для избранного", "Open the player window for favorites");
        text(g, CustomFont.regular().ellipsize(favoriteText, 11, Math.max(1, rw - 150)), rx + 36, bodyTop + 8, MUTED);
        button(g, rx + rw - 102, bodyTop + 3, 102, tr("Моя музыка", "My music"), mx, my,
                () -> minecraft.gui.setScreen(new LocalMusicScreen(this)));
        UiIcons.draw(g, "volume", lx, bodyBottom - 17, 14, sample.canControlVolume() ? TEXT : MUTED);
        volumeBar = new Rect(lx + 22, bodyBottom - 18, Math.max(1, lw - 59), 14);
        double level = volume.active() ? volume.value() : sample.volume();
        slider(g, volumeBar, Double.isFinite(level) ? level : 0, sample.canControlVolume());
        String percentage = sample.canControlVolume() ? Math.round(level * 100) + "%" : "—";
        text(g, percentage, lx + lw - 32, bodyBottom - 16, MUTED);
        lyricsArea = new Rect(rx, bodyTop + 44, rw, Math.max(1, bodyBottom - bodyTop - 77));
        drawLyrics(g, sample, position, mx, my, now);
        button(g, rx, bodyBottom - 22, Math.min(180, rw), BloodHelperClient.lyrics().hasSyncedLyrics() ? tr("К текущей строке", "Follow current line") : tr("К началу текста", "Top of lyrics"), mx, my, () -> { manualScrollUntil = 0; if (!BloodHelperClient.lyrics().hasSyncedLyrics()) lyricScroll = 0; });
        footer(g, now < noticeUntil ? notice : (BloodHelperClient.lyrics().hasSyncedLyrics() ? tr("Нажми на строку текста, чтобы перейти к ней", "Click a lyric line to jump to it")
                : BloodHelperClient.lyrics().displayLines().isEmpty() ? tr("Положи файл .lrc рядом с треком", "Place an .lrc file next to the track")
                : tr("Текст без таймкодов · прокручивай колёсиком", "Plain lyrics · scroll with the mouse wheel")));
        frameNanos = now;
    }
    private void transport(String command) {
        if (controlsAvailable && renderedTrack.equals(BloodHelperClient.media().snapshot().trackToken())) BloodHelperClient.musicCommand(command);
    }
    private void iconButton(GuiGraphicsExtractor g, int x, int y, int w, String icon, boolean enabled, boolean accent, int mx, int my, Runnable callback) {
        int h = w == 48 ? 34 : 28;
        var hit = new Action(x, y, w, h, () -> { if (enabled) callback.run(); }); actions.add(hit);
        int fill = accent ? UiDraw.alpha(BloodHelperClient.config().accent, 70) : ThemeColors.surface(hit.contains(mx, my) ? 0xFF444A56 : 0xFF292E38);
        UiDraw.rounded(g, x, y, w, h, 9, fill);
        UiIcons.draw(g, icon, x + (w - 18) / 2, y + (h - 18) / 2, 18, enabled ? TEXT : MUTED);
    }
    private static void slider(GuiGraphicsExtractor g, Rect rect, double ratio, boolean enabled) {
        UiDraw.rounded(g, rect.x, rect.y + 5, rect.width, 3, 1, ThemeColors.surface(0xFF484D57));
        int amount = (int)Math.round(rect.width * Math.clamp(ratio, 0, 1));
        if (amount > 0) UiDraw.rounded(g, rect.x, rect.y + 5, amount, 3, 1, enabled ? ThemeColors.accent() : MUTED);
        if (enabled) UiDraw.rounded(g, rect.x + Math.clamp(amount - 3, 0, Math.max(0, rect.width - 6)), rect.y + 3, 7, 7, 3, ThemeColors.text(TEXT));
    }
    private void drawLyrics(GuiGraphicsExtractor g, MediaSnapshot sample, long position, int mx, int my, long now) {
        var lyrics = BloodHelperClient.lyrics();
        var settings = BloodHelperClient.config().music;
        List<LyricLine> lines = sample.available() ? lyrics.displayLines() : List.of();
        if (lines != cachedLines || cachedWidth != lyricsArea.width) {
            cachedLines = lines; cachedWidth = lyricsArea.width;
            List<Cue> next = new ArrayList<>(); int y = 0;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).text().isBlank()) continue;
                List<String> wrapped = CustomFont.medium().wrap(lines.get(i).text(), 15, Math.max(1, lyricsArea.width - 20));
                int h = Math.max(1, wrapped.size()) * 20 + 18;
                next.add(new Cue(i, y, h, wrapped)); y += h;
            }
            cues = List.copyOf(next); lyricsHeight = y;
        }
        boolean timed = lyrics.hasSyncedLyrics();
        int index = timed ? LrcParser.indexAt(lines, position + lyrics.offsetMs(settings)) : -1;
        lyricTransition.update(lyrics.trackKey(),index,position,now,BloodHelperClient.config().animations);
        double max = Math.max(0, lyricsHeight - lyricsArea.height);
        if (timed && now >= manualScrollUntil && !cues.isEmpty()) {
            Cue active = cues.stream().filter(c -> c.index >= Math.max(0, index)).findFirst().orElse(cues.getLast());
            double target = Math.clamp(active.y - lyricsArea.height * .35, 0, max);
            double dt = frameNanos == 0 ? 1 : Math.clamp((now - frameNanos) / 1e9, 0, .1);
            lyricScroll += (target - lyricScroll) * (BloodHelperClient.config().animations ? 1 - Math.exp(-dt * 9) : 1);
        }
        lyricScroll = Math.clamp(lyricScroll, 0, max);
        g.enableScissor(lyricsArea.x, lyricsArea.y, lyricsArea.x + lyricsArea.width, lyricsArea.y + lyricsArea.height);
        if (cues.isEmpty()) {
            String status = switch (lyrics.status()) {
                case LOADING -> tr("Ищем текст песни…", "Looking for lyrics…");
                case ERROR -> tr("Не удалось загрузить текст", "Could not load lyrics");
                default -> tr("Текст этой песни пока не найден", "Lyrics for this song have not been found");
            };
            int y = lyricsArea.y + 20;
            for (String line : CustomFont.regular().wrap(status, 13, Math.max(1, lyricsArea.width - 20))) {
                CustomFont.regular().draw(g, line, lyricsArea.x + 8, y, 13, MUTED); y += 20;
            }
        }
        for (Cue cue : cues) {
            int y = lyricsArea.y + cue.y - (int)Math.round(lyricScroll);
            if (y + cue.height <= lyricsArea.y || y >= lyricsArea.y + lyricsArea.height) continue;
            boolean active = cue.index == index;
            double emphasis=lyricTransition.weight(cue.index,now);
            boolean hover = mx >= lyricsArea.x && mx < lyricsArea.x + lyricsArea.width && my >= Math.max(y, lyricsArea.y)
                    && my < Math.min(y + cue.height, lyricsArea.y + lyricsArea.height);
            if (emphasis>.01 || hover) UiDraw.rounded(g, lyricsArea.x, y, lyricsArea.width - 4, cue.height - 4, 7,
                    UiDraw.alpha(BloodHelperClient.config().accent, (int)Math.max(32*emphasis,hover?16:0)));
            int textOffset=0;
            for (String line : cue.lines) {
                var source=lines.get(cue.index);int start=source.text().indexOf(line,textOffset);
                if(start<0)start=textOffset;
                CustomFont.medium().draw(g,line,lyricsArea.x+8,y+6,15,UiDraw.blend(MUTED,TEXT,emphasis*(source.wordTimed()?.45:1)));
                if(active&&source.wordTimed())ru.bloodhelper.client.lyrics.LyricHighlight.draw(g,CustomFont.medium(),source,line,start,
                        lyricsArea.x+8,y+6,15,UiDraw.blend(BloodHelperClient.config().accent,TEXT,.65),position+lyrics.offsetMs(settings));
                textOffset=start+line.length();y+=20;
            }
        }
        g.disableScissor();
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return super.panelMouseClicked(event, doubled);
        var sample = BloodHelperClient.media().snapshot();
        if (seekBar != null && seekBar.contains(event.x(), event.y())) {
            if (renderedTrack.equals(sample.trackToken())) seek.begin(sample, seekBar.ratio(event.x()));
            return true;
        }
        if (volumeBar != null && volumeBar.contains(event.x(), event.y())) {
            if (sample.canControlVolume() && renderedVolume.equals(sample.volumeTargetToken())) {
                volume.begin(renderedVolume, volumeBar.ratio(event.x())); sendVolume(false);
            }
            return true;
        }
        if (lyricsArea != null && lyricsArea.contains(event.x(), event.y())) {
            if (BloodHelperClient.lyrics().hasSyncedLyrics() && sample.canSeek() && renderedTrack.equals(sample.trackToken())) {
                double y = event.y() - lyricsArea.y + lyricScroll;
                for (Cue cue : cues) if (y >= cue.y && y < cue.y + cue.height && cue.index < cachedLines.size()) {
                    long target = Math.clamp(cachedLines.get(cue.index).timestampMs() - BloodHelperClient.lyrics().offsetMs(BloodHelperClient.config().music), 0, sample.durationMs());
                    if (seek.begin(sample, target / (double)Math.max(1, sample.durationMs()))) commitSeek();
                    manualScrollUntil = 0; break;
                }
            }
            return true;
        }
        return super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && seek.dragging()) { seek.move(seekBar.ratio(event.x())); return true; }
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && volume.active()) { volume.move(volumeBar.ratio(event.x())); sendVolume(false); return true; }
        return super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && seek.dragging()) {
            seek.move(seekBar.ratio(event.x())); commitSeek(); return true;
        }
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && volume.active()) { volume.move(volumeBar.ratio(event.x())); sendVolume(true); volume.cancel(); return true; }
        return super.panelMouseReleased(event);
    }
    @Override protected boolean panelMouseScrolled(double x, double y, double horizontal, double vertical) {
        if (lyricsArea != null && lyricsArea.contains(x, y)) {
            manualScrollUntil = System.nanoTime() + 8_000_000_000L;
            lyricScroll = Math.clamp(lyricScroll - vertical * 36, 0, Math.max(0, lyricsHeight - lyricsArea.height));
            return true;
        }
        return false;
    }
    private void commitSeek() {
        long request = BloodHelperClient.media().seekTo(seek.target(), seek.token());
        seek.submitted(request, System.nanoTime());
        if (request == 0) { notice = tr("Плеер не принял перемотку", "Player could not seek"); noticeUntil = System.nanoTime() + 2_000_000_000L; }
    }
    private void sendVolume(boolean release) {
        if (!volume.retain(BloodHelperClient.media().snapshot().volumeTargetToken())) return;
        double amount = volume.request(System.nanoTime(), release);
        if (Double.isFinite(amount)) BloodHelperClient.media().setVolume(amount, volume.target());
    }
    private static String time(long ms) { long seconds = Math.max(0, ms / 1000); return seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60); }
}
