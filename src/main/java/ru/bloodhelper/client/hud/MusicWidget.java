package ru.bloodhelper.client.hud;

import ru.bloodhelper.client.gui.RenderQuality;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.music.MediaSnapshot;
import ru.bloodhelper.client.modules.CombatHudModule;

/** Compact music Island. Editor previews never register controls or touch the media session. */
public final class MusicWidget {
    private static final Identifier COVER = Identifier.fromNamespaceAndPath("bloodhelper", "media/cover");
    private static final Map<String, HudRenderer.Bounds> controls = new LinkedHashMap<>();
    private static long coverRevision = Long.MIN_VALUE;
    private static int coverWidth, coverHeight;
    private static float islandWidth = 214, islandHeight = 75;
    private static long frameTime;
    private static final HudMotion motion = new HudMotion();
    private static final Map<String, Long> pressedAt = new LinkedHashMap<>();
    private static HudRenderer.Bounds seekTrack;
    private static HudRenderer.Bounds lastIslandBounds;
    private static boolean controlsExpanded;
    private static double seekLeft, seekWidth, knobX, knobY, knobHitRadius, seekBottom;
    private static String renderedTrack = "", gestureTrack = "", motionTrack = "";
    private static boolean seeking;
    private static long seekPosition, seekDuration, pendingRequest, pendingPosition, pendingSince, seekNoticeUntil;
    private static final Map<String, Marquee> marquees = new LinkedHashMap<>();
    private static final ru.bloodhelper.client.lyrics.LyricRibbon lyricRibbon = new ru.bloodhelper.client.lyrics.LyricRibbon();
    private static ru.bloodhelper.client.lyrics.LyricRibbon.Frame ribbonFrame = ru.bloodhelper.client.lyrics.LyricRibbon.Frame.empty(3);
    private static double wavePhase;
    private static long waveFrame;
    private static final VolumeDrag volumeDrag = new VolumeDrag();
    private static boolean volumeOpen;
    private static HudRenderer.Bounds volumeButton, volumeTrack, volumePane;
    private static double volumeLeft, volumeWidth, volumeVisibility, volumeHintVisibility;
    private static String renderedVolumeTarget = "", volumeHint = "";
    private static VolumeGeometry volumeGeometry;
    public static HudRenderer.Bounds islandBounds() { return lastIslandBounds; }
    private static HudRenderer.Bounds favoriteButton;
    private static String renderedFavoriteTrack = "";
    private static FavoriteGeometry favoriteGeometry;
    private static final ru.bloodhelper.client.music.MediaDisplayTransition displayTransition = new ru.bloodhelper.client.music.MediaDisplayTransition();
    private static String retainedLyric = "";
    private static int retainedCountdown;
    public static boolean displayingTrackTransition() { return displayTransition.holding(); }

    public record VolumeGeometry(HudRenderer.Bounds button, HudRenderer.Bounds track,
                                 double left, double width, double value,
                                 boolean supported, boolean expanded, boolean dragging) { }
    /** The real rendered control bounds, for accessibility/probes without issuing media commands. */
    public static VolumeGeometry volumeGeometry() { return volumeGeometry; }
    public record FavoriteGeometry(HudRenderer.Bounds button, boolean supported, boolean saved, boolean pending) { }
    public static FavoriteGeometry favoriteGeometry() { return favoriteGeometry; }

    /** Current measured footprint for a new default watermark beside a user-positioned Island. */
    static HudLayout.Placement reservedPlacement(ClientConfig c, int width, int height) {
        if (!c.music.enabled || c.music.hideWhenIdle && !BloodHelperClient.media().snapshot().available()
                && !displayTransition.holding()) return null;
        var p = c.music.position;
        return HudLayout.place(width, height, Math.round(islandWidth), Math.round(islandHeight),
                p.scale, p.x, p.y, "CENTER", false);
    }

    private MusicWidget() { }

    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        clearControls();
        MediaSnapshot media = preview
                ? new MediaSnapshot(HudStyle.tr("Ночной город", "City at night"),
                    HudStyle.tr("Демонстрация", "Preview"), 84000, 212000, true, null, -1)
                : displayTransition.observe(BloodHelperClient.media().snapshot(), System.nanoTime());
        boolean holding = !preview && displayTransition.holding();
        boolean interactive = canInteract(c, preview);
        if (!holding) controlsExpanded = !CombatHudModule.compactMusic(c) || interactive
                && ((lastIslandBounds != null && lastIslandBounds.contains(mouseX(), mouseY()))
                    || seeking || volumeDrag.active());
        if (!interactive) cancelInteraction();
        if (!media.canSeek() || !c.music.showProgress || !controlsExpanded
                || !media.trackToken().equals(gestureTrack)) cancelSeeking();
        if (!controlsExpanded || !c.music.showControls || !media.canControlVolume()) cancelVolume();
        if (volumeDrag.active()) {
            volumeDrag.retain(media.volumeTargetToken());
            dispatchVolume(System.nanoTime(), false);
        }
        if (!media.trackToken().equals(motionTrack)) {
            motion.reset();
            motionTrack = media.trackToken();
            seekNoticeUntil = 0;
            marquees.clear(); waveFrame = 0; wavePhase = 0;
        }
        if (!preview && !media.available()) releaseCover();
        if (!preview && c.music.hideWhenIdle && !media.available()) {
            frameTime = 0;
            lastIslandBounds = null;
            return;
        }
        long position = preview ? media.positionMs() : BloodHelperClient.playbackPosition(media);
        long now = System.nanoTime();
        if (pendingRequest != 0) {
            boolean answered = media.seekRequestId() == pendingRequest;
            if (answered && !media.seekAccepted()) {
                pendingRequest = 0;
                seekNoticeUntil = now + 2_500_000_000L;
            } else if (ru.bloodhelper.client.music.MediaSeekConfirmation.arrived(
                    media, pendingRequest, pendingPosition, now - pendingSince)) pendingRequest = 0;
            else if (now - pendingSince > 4_000_000_000L) {
                pendingRequest = 0;
                seekNoticeUntil = now + 2_500_000_000L;
            }
        }
        if (seeking) position = seekPosition;
        else if (pendingRequest != 0) position = pendingPosition;
        String lyric = "";
        int countdown = 0;
        if (c.music.lyricsMode.equals("ISLAND") || c.music.lyricsMode.equals("BOTH")) {
            lyric = preview ? HudStyle.tr("Огни останутся с нами", "The lights stay with us")
                    : BloodHelperClient.lyrics().currentLine(position, c.music);
            if (!preview && lyric.isBlank()) countdown = BloodHelperClient.lyrics().countdownSeconds(position, c.music);
        }
        if (!holding) {
            if (lyric.isBlank()) {
                lyricRibbon.clear();
                ribbonFrame = ru.bloodhelper.client.lyrics.LyricRibbon.Frame.empty(c.music.hudLyricLines);
            } else {
                var cues = preview ? java.util.List.of(
                        new ru.bloodhelper.client.lyrics.LyricLine(0, HudStyle.tr("И город медленно уснёт", "The city slowly falls asleep")),
                        new ru.bloodhelper.client.lyrics.LyricLine(1000, lyric),
                        new ru.bloodhelper.client.lyrics.LyricLine(2000, HudStyle.tr("До первых утренних лучей", "Until the first morning light")))
                        : BloodHelperClient.lyrics().lines(c.music);
                ribbonFrame = lyricRibbon.update(preview ? "preview" : BloodHelperClient.lyrics().trackKey(), cues,
                        preview ? 1000 : position + BloodHelperClient.lyrics().offsetMs(c.music), c.music.hudLyricLines,
                        now, c.animations && !preview);
            }
        }
        if (holding) { lyric = retainedLyric; countdown = retainedCountdown; }
        else if (!preview) { retainedLyric = lyric; retainedCountdown = countdown; }
        renderFrame(g, c, media, position, lyric, countdown, preview);
    }

    private static void renderFrame(GuiGraphicsExtractor g, ClientConfig c, MediaSnapshot media,
                                    long position, String lyric, int countdown, boolean preview) {
        var settings = c.music;
        boolean expanded = controlsExpanded;
        boolean showLyric = !c.simpleHud && expanded && (!lyric.isBlank() || countdown > 0);
        long now = System.nanoTime();
        volumeVisibility = motion.value("volume-expanded", volumeOpen ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(190));
        int volumeHeight = expanded ? (int)Math.round(24 * volumeVisibility) : 0;
        int rowY = settings.showProgress ? 44 : 38;
        int bodyBottom = settings.showControls ? rowY + 22 : settings.showProgress ? rowY + 12 : 38;
        int lyricY = bodyBottom + 7 + volumeHeight;
        int targetWidth = expanded ? 214 : 190;
        int targetHeight = expanded ? (showLyric ? lyricY + (countdown > 0 ? 20 : ribbonFrame.height()) : bodyBottom + 9 + volumeHeight) : 36;
        double dt = frameTime == 0 ? 1 : Math.min(.1, (now - frameTime) / 1e9);
        double blend = c.animations && !preview && frameTime != 0 && now - frameTime < 500_000_000L ? 1 - Math.exp(-dt * 24) : 1;
        frameTime = now;
        islandWidth += (targetWidth - islandWidth) * blend;
        islandHeight += (targetHeight - islandHeight) * blend;
        int w = Math.round(islandWidth), h = Math.round(islandHeight);
        HudRenderer.Bounds box = HudRenderer.begin(g, "music", settings.position, "CENTER", false, w, h);
        lastIslandBounds = box;
        double scale = HudRenderer.renderedScale("music");

        int radius = expanded ? 14 : 20;
        HudStyle.surface(g, 0, 0, w, h, radius, c);
        // Height transitions must not leave newly appearing lyrics outside the pill.
        g.enableScissor(1, 1, w - 1, h - 1);
        int coverSize = expanded ? 28 : 22;
        int coverX = 11, coverY = 7;
        // Symmetric gutters put both text baselines on the transport button's
        // centerline, while keeping the artwork and activity indicator clear.
        int textX = Math.max(settings.showCover && !c.simpleHud ? coverX + coverSize + 8 : 14, 33);
        int textWidth = Math.max(0, w - textX * 2);
        if (!preview) updateCover(media);
        if (settings.showCover && !c.simpleHud) drawCover(g, coverX, coverY, coverSize, c, preview);
        String title = media.available() ? media.title() : HudStyle.tr(c, "Музыка", "Music");
        if (title.isBlank()) title = HudStyle.tr("Без названия", "Untitled");
        String artist = media.available() ? media.artist() : mediaStatus();
        if (media.available() && artist.isBlank()) artist = HudStyle.tr("Неизвестный исполнитель", "Unknown artist");
        if (!preview && now < seekNoticeUntil) artist = HudStyle.tr("Плеер не подтвердил перемотку", "Player did not confirm seeking");
        scrollingText(g, "title", title, CustomFont.medium(), textX, expanded ? 7 : 4,
                textWidth, expanded ? 11 : 10, HudStyle.TEXT, media.playing(), c, preview, now);
        if (!c.simpleHud) scrollingText(g, "artist", artist, CustomFont.regular(), textX, expanded ? 23 : 20,
                textWidth, 9, HudStyle.MUTED, media.playing(), c, preview, now);
        boolean volumeAffordance = expanded && settings.showControls && canInteract(c, preview);
        double volumeButtonVisibility = motion.value("volume-affordance", volumeAffordance ? 1 : 0,
                now, c.animations && !preview, RenderQuality.animationMillis(140));
        if (!c.simpleHud && volumeButtonVisibility < .999)
            drawActivity(g, w - 32, expanded ? 20 : 18, media.playing(), c, preview, now, 1 - volumeButtonVisibility);
        if (volumeButtonVisibility > .001) {
            drawVolumeButton(g, box, w, scale, media, c, preview, now, volumeButtonVisibility);
            drawFavoriteButton(g, box, w, scale, media, c, preview, now, volumeButtonVisibility);
        }
        else volumeHintVisibility = 0;

        if (expanded) {
            if (settings.showProgress) {
                drawProgress(g, box, w, scale, media, position, c, preview, now);
            }
            if (settings.showControls || settings.showProgress) {
                int timeY = rowY + (settings.showControls ? 7 : 1);
                String current = media.available() ? time(position) : "—:—";
                String total = media.available() && media.durationMs() > 0 ? time(media.durationMs()) : "—:—";
                // Very long streams still cannot run into the center transport buttons.
                current = HudStyle.fitLabel(current, 49);
                total = HudStyle.fitLabel(total, 49);
                HudStyle.label(g, current, 14, timeY, HudStyle.MUTED, true);
                HudStyle.label(g, total, w - 14 - HudStyle.labelWidth(total), timeY, HudStyle.MUTED, true);
            }
            if (settings.showControls) {
                boolean active = media.available();
                control(g, box, "previous", w / 2 - 41, rowY, 22, scale, active, media.playing(), preview, c, now);
                control(g, box, "toggle", w / 2 - 13, rowY, 26, scale, active, media.playing(), preview, c, now);
                control(g, box, "next", w / 2 + 19, rowY, 22, scale, active, media.playing(), preview, c, now);
            }
            if (volumeVisibility > .001)
                drawVolumeSlider(g, box, w, bodyBottom + 5, scale, media, c, preview, now);
            if (showLyric) {
                if (countdown > 0) renderCountdown(g, countdown, position, 14, lyricY, w - 28, c);
                else {
                    renderIslandRibbon(g, position, 14, lyricY, w - 28, c, preview);
                }
            }
        }
        g.disableScissor();
        if (volumeHintVisibility < .01) renderSeekHint(g, w, h);
        renderVolumeHint(g, w, h);
        g.pose().popMatrix();
    }

    public static void renderArtwork(GuiGraphicsExtractor g, int x, int y, int size, MediaSnapshot media) {
        updateCover(media);
        drawCover(g, x, y, size, BloodHelperClient.config(), false);
    }

    private static void drawCover(GuiGraphicsExtractor g, int x, int y, int size, ClientConfig c, boolean preview) {
        UiDraw.rounded(g, x, y, size, size, 7, ThemeColors.surface(0xFF242730));
        if (!preview && coverWidth > 0 && coverHeight > 0) {
            // Fit the full artwork without stretching non-square media thumbnails.
            double fit = (double) (size - 4) / Math.max(coverWidth, coverHeight);
            int drawWidth = Math.max(1, (int) Math.round(coverWidth * fit));
            int drawHeight = Math.max(1, (int) Math.round(coverHeight * fit));
            g.blit(RenderPipelines.GUI_TEXTURED, COVER, x + (size - drawWidth) / 2,
                    y + (size - drawHeight) / 2, 0, 0, drawWidth, drawHeight,
                    coverWidth, coverHeight, coverWidth, coverHeight);
        } else {
            UiIcons.draw(g, "music", x + 3, y + 3, size - 6,
                    preview ? c.accent : HudStyle.MUTED);
        }
    }

    private static void drawActivity(GuiGraphicsExtractor g, int x, int centerY, boolean playing,
                                     ClientConfig c, boolean preview, long now, double opacity) {
        if (waveFrame != 0 && playing && c.animations && !preview)
            wavePhase += Math.min(.1, Math.max(0,(now-waveFrame)/1e9))*4.2;
        waveFrame = now;
        double energy = motion.value("wave-energy", playing ? 1 : .12, now, c.animations && !preview, RenderQuality.animationMillis(280));
        UiIcons.wave(g,x,centerY-6,21,12,preview || !c.animations ? .8 : wavePhase,energy,
                UiDraw.alpha(playing ? c.accent : HudStyle.FAINT, (int)(255 * opacity)));
    }

    private static void drawVolumeButton(GuiGraphicsExtractor g, HudRenderer.Bounds box, int width, double scale,
                                         MediaSnapshot media, ClientConfig c, boolean preview, long now, double visibility) {
        boolean interactive = canInteract(c, preview);
        boolean supported = media.available() && media.canControlVolume();
        HudRenderer.Bounds hit = clippedBounds(box, width - 34, 20, 24, 15, scale);
        boolean hovered = interactive && hit != null && hit.contains(mouseX(), mouseY());
        double hover = motion.value("volume-button-hover", hovered ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(150));
        int opacity = (int)Math.round(255 * visibility);
        g.pose().pushMatrix();
        g.pose().translate(width - 22, (float)(27.5 - hover));
        if (volumeOpen || hover > .001)
            UiDraw.rounded(g, -12, -7, 24, 15, 5, UiDraw.alpha(c.accent,
                    (int)(visibility * (volumeOpen ? 28 : hover * 22))));
        float size = (float)(1 + .07 * hover);
        g.pose().scale(size, size);
        UiIcons.draw(g, "volume", -7, -7, 14,
                UiDraw.alpha(supported ? HudStyle.TEXT : HudStyle.FAINT, opacity));
        g.pose().popMatrix();
        if (interactive && hit != null) {
            volumeButton = hit;
            renderedVolumeTarget = media.volumeTargetToken();
            volumeGeometry = new VolumeGeometry(hit, null, 0, 0, media.volume(), supported, volumeOpen, volumeDrag.active());
        }
        boolean hint = hovered && (!volumeOpen || !supported);
        volumeHintVisibility = motion.value("volume-hint", hint ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(140));
        if (hint) volumeHint = supported
                ? HudStyle.tr("Громкость плеера", "Player volume") + ": " + Math.round(media.volume() * 100) + "%"
                : HudStyle.tr("Громкость этого плеера недоступна", "Volume unavailable for this player");
    }

    private static void drawFavoriteButton(GuiGraphicsExtractor g, HudRenderer.Bounds box, int width, double scale,
                                          MediaSnapshot media, ClientConfig c, boolean preview, long now, double visibility) {
        boolean interactive = canInteract(c, preview);
        var state = media.favorite();
        boolean pending = !preview && BloodHelperClient.media().favoritePending();
        HudRenderer.Bounds hit = clippedBounds(box, width - 34, 3, 24, 16, scale);
        boolean hover = interactive && hit != null && hit.contains(mouseX(), mouseY());
        double lift = motion.value("favorite-hover", hover ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(150));
        int color = state.saved() ? c.accent : state.available() && !pending ? HudStyle.TEXT : HudStyle.FAINT;
        if (lift > .001 || state.saved()) UiDraw.rounded(g, width - 34, 3, 24, 16, 5,
                UiDraw.alpha(c.accent, (int)((state.saved() ? 22 : 22 * lift) * visibility)));
        UiIcons.draw(g, "heart", width - 29, 4 - (int)Math.round(lift), 14,
                UiDraw.alpha(color, (int)(255 * visibility)));
        if (interactive && hit != null) {
            favoriteButton = hit;
            renderedFavoriteTrack = media.trackToken();
            favoriteGeometry = new FavoriteGeometry(hit, state.available(), state.saved(), pending);
        }
        if (hover) {
            volumeHintVisibility = 1;
            volumeHint = pending ? HudStyle.tr("Добавляем в избранное…", "Adding to favorites…")
                    : state.saved() ? HudStyle.tr("В избранном", "In favorites")
                    : state.status().equals("not_confirmed") ? HudStyle.tr("Плеер не подтвердил лайк", "Player did not confirm the like")
                    : state.canAdd() ? HudStyle.tr("Добавить в избранное", "Add to favorites")
                    : state.status().equals("unsupported") ? HudStyle.tr("Плеер не поддерживает избранное", "Player favorites unsupported")
                    : HudStyle.tr("Открой окно плеера для избранного", "Open the player window for favorites");
        }
    }

    private static void drawVolumeSlider(GuiGraphicsExtractor g, HudRenderer.Bounds box, int width, int y, double scale,
                                         MediaSnapshot media, ClientConfig c, boolean preview, long now) {
        int left = 34, trackWidth = width - 81, centerY = y + 9;
        boolean supported = media.available() && media.canControlVolume();
        boolean interactive = supported && canInteract(c, preview) && volumeOpen && volumeVisibility > .8;
        HudRenderer.Bounds hit = clippedBounds(box, left - 4, centerY - 8, trackWidth + 8, 16, scale);
        boolean hovered = interactive && hit != null && hit.contains(mouseX(), mouseY());
        double hover = motion.value("volume-track-hover", hovered || volumeDrag.active() ? 1 : 0,
                now, c.animations && !preview, RenderQuality.animationMillis(130));
        double value = volumeDrag.active() ? volumeDrag.value() : media.volume();
        double display = motion.value("volume-position", value, now, c.animations && !preview && !volumeDrag.active(), RenderQuality.animationMillis(120));
        int opacity = (int)Math.round(255 * volumeVisibility);
        UiIcons.draw(g, "volume", 13, centerY - 6, 12, UiDraw.alpha(HudStyle.MUTED, opacity));
        g.pose().pushMatrix();
        g.pose().translate(0, (float)-hover);
        HudStyle.progress(g, left, centerY - 1, trackWidth, (float)display, c.accent, volumeVisibility);
        g.pose().translate((float)(left + trackWidth * display), centerY);
        float knobScale = (float)(1 + .35 * hover);
        g.pose().scale(knobScale, knobScale);
        UiDraw.rounded(g, -3, -3, 6, 6, 3, ThemeColors.icon(UiDraw.alpha(HudStyle.TEXT, opacity)));
        g.pose().popMatrix();
        String percent = Math.round(value * 100) + "%";
        HudStyle.label(g, percent, width - 14 - HudStyle.labelWidth(percent), centerY - 4,
                UiDraw.alpha(HudStyle.MUTED, opacity), false);
        if (interactive && hit != null) {
            volumeTrack = hit;
            volumePane = clippedBounds(box, 11, y, width - 22, 20, scale);
            volumeLeft = box.x() + left * scale;
            volumeWidth = trackWidth * scale;
            renderedVolumeTarget = media.volumeTargetToken();
            volumeGeometry = new VolumeGeometry(volumeButton, hit, volumeLeft, volumeWidth, value,
                    true, true, volumeDrag.active());
        }
    }

    private static int hintY(int height) {
        // Tooltips live outside the island, never over its title, author or transport controls.
        var box = HudRenderer.bounds().get("music");
        double scale = HudRenderer.renderedScale("music");
        return box != null && box.y() + (height + 20) * scale > Minecraft.getInstance().getWindow().getGuiScaledHeight()
                ? -19 : height + 5;
    }

    private static void renderVolumeHint(GuiGraphicsExtractor g, int width, int height) {
        if (volumeHintVisibility < .01 || volumeHint.isBlank()) return;
        String hint = HudStyle.fitLabel(volumeHint, width - 18);
        int tipWidth = HudStyle.labelWidth(hint) + 10;
        int x = Math.max(4, width - tipWidth - 6);
        int y = hintY(height);
        g.pose().pushMatrix();
        g.pose().translate(0, (float)((1 - volumeHintVisibility) * -2));
        UiDraw.rounded(g, x, y, tipWidth, 14, 5,
                ThemeColors.surface(UiDraw.alpha(0x201B1F, (int)(245 * volumeHintVisibility))));
        HudStyle.label(g, hint, x + 5, y + 3, UiDraw.alpha(HudStyle.TEXT, (int)(255 * volumeHintVisibility)), false);
        g.pose().popMatrix();
    }

    private static final class Marquee {
        String text = "";
        long previous;
        double elapsed;
        double time(String value,long now,boolean advance) {
            if(!value.equals(text)) { text=value; elapsed=0; previous=now; }
            if(previous!=0 && advance) elapsed+=Math.min(.1,Math.max(0,(now-previous)/1e9));
            previous=now;
            return elapsed;
        }
    }

    private static void scrollingText(GuiGraphicsExtractor g,String key,String value,CustomFont font,
                                      int x,int y,int width,float size,int color,boolean playing,
                                      ClientConfig c,boolean preview,long now) {
        boolean animate=c.animations && !preview;
        double elapsed=marquees.computeIfAbsent(key,unused->new Marquee()).time(value,now,playing && animate);
        String text=animate?value:font.ellipsize(value,size,width);
        double offset=MusicTextMotion.offset(font.width(text,size),width,elapsed,0,true);
        g.enableScissor(x,y-1,x+width,y+(int)Math.ceil(font.lineHeight(size))+1);
        drawText(g,font,text,(float)(x+offset),y,size,color,c);
        g.disableScissor();
    }

    private static void drawText(GuiGraphicsExtractor g,CustomFont font,String text,float x,float y,float size,int color,ClientConfig c) {
        if(c.textShadow && ru.bloodhelper.client.gui.RenderQuality.shadows()) font.drawRaw(g,text,x+.5f,y+.5f,size,UiDraw.alpha(0,(color>>>24)/2));
        font.draw(g,text,x,y,size,color);
    }

    private static void renderCountdown(GuiGraphicsExtractor g,int count,long position,int x,int y,int width,ClientConfig c) {
        double pulse=1;
        if(c.animations) {
            long start=0;
            for(var line:BloodHelperClient.lyrics().lines(c.music)) if(!line.text().isBlank()) { start=line.timestampMs();break; }
            long remaining=Math.max(0,start-position-BloodHelperClient.lyrics().offsetMs(c.music));
            double elapsed=1-Math.clamp((remaining-(count-1)*1000)/1000.,0,1);
            pulse=1+.14*Math.exp(-elapsed*7);
        }
        String text=Integer.toString(count);
        CustomFont font=CustomFont.medium();float size=11.5f;
        g.pose().pushMatrix();
        g.pose().translate(x+width/2f,y+7);
        g.pose().scale((float)pulse,(float)pulse);
        drawText(g,font,text,-font.width(text,size)/2,-7,size,c.accent,c);
        g.pose().popMatrix();
    }

    private static void renderIslandRibbon(GuiGraphicsExtractor g, long position, int x,
                                           int y, int width, ClientConfig c, boolean preview) {
        CustomFont font = CustomFont.medium();
        float size = 10.5f;
        var active = preview ? null : BloodHelperClient.lyrics().current(position, c.music);
        long time = position + BloodHelperClient.lyrics().offsetMs(c.music);
        double elapsed = active == null ? 0 : Math.max(0, time - active.line().timestampMs()) / 1000.;
        double cueSeconds = active == null ? 1 : Math.max(.001, (active.endMs() - active.line().timestampMs()) / 1000.);
        // Every nested clip/matrix is paired, including gradient and word-timing draws.
        // The caller's island clip must survive this renderer unchanged.
        g.enableScissor(x, y - 2, x + width, y + ribbonFrame.height() - 2);
        try {
            for (var row : ribbonFrame.rows()) {
                String text = row.active() && c.animations && !preview ? row.line().text()
                        : font.ellipsize(row.line().text(), size, width);
                float lineWidth = font.width(text, size);
                float textX = row.active() && c.animations && !preview
                        ? (float) (MusicTextMotion.offset(lineWidth, width, elapsed, cueSeconds, false) - width / 2.)
                        : -lineWidth / 2;
                int opacity = (int) Math.round(255 * row.opacity());
                g.pose().pushMatrix();
                try {
                    g.pose().translate(x + width / 2f, (float) (y + ribbonFrame.centerOffset() + row.y()));
                    g.pose().scale((float) row.scaleX(), (float) row.scaleY());
                    drawRibbonText(g, font, text, textX, -7, size, opacity, row.focus(), row.upcoming(), c);
                    if (row.active() && active != null && active.line().wordTimed() && text.equals(active.line().text()))
                        ru.bloodhelper.client.lyrics.LyricHighlight.draw(g, font, active.line(), text, 0, textX, -7, size,
                                UiDraw.alpha(UiDraw.blend(c.accent, 0xFFFFFFFF, .7), (int) (opacity * row.focus())), time);
                } finally { g.pose().popMatrix(); }
            }
        } finally { g.disableScissor(); }
    }

    private static void drawRibbonText(GuiGraphicsExtractor g, CustomFont font, String text, float x,
                                       float y, float size, int opacity, double focus, double upcoming, ClientConfig c) {
        if (c.music.lyricColor.equals("GRADIENT")) {
            MusicTextMotion.gradient(text, x, font.width(text, size), (complete, left, right, blend) -> {
                g.enableScissor(left, (int) Math.floor(y) - 2, right, (int) Math.ceil(y) + 18);
                try {
                    int color = ribbonColor(UiDraw.blend(c.accent, 0xFFFFFFFF, blend), focus, upcoming);
                    drawText(g, font, complete, x, y, size, UiDraw.alpha(color, opacity), c);
                } finally { g.disableScissor(); }
            });
        } else {
            int base = c.music.lyricColor.equals("WHITE") ? HudStyle.TEXT : c.accent;
            drawText(g, font, text, x, y, size, UiDraw.alpha(ribbonColor(base, focus, upcoming), opacity), c);
        }
    }

    private static int ribbonColor(int base, double focus, double upcoming) {
        int faded = UiDraw.blend(HudStyle.MUTED, base, focus);
        return UiDraw.blend(faded, 0xFFFF858F, upcoming * .82);
    }

    private static SeekHint seekHint, lastSeekHint;
    private static double seekHintVisibility;
    private static InteractionGeometry geometry;
    public record InteractionGeometry(HudRenderer.Bounds track, double knobX, double knobY,
                                      double knobRadius, double trackLift, double knobScale,
                                      long hoverPositionMs, boolean seeking) { }
    private record SeekHint(int x, int y, String text) { }

    /** Read-only geometry also lets the isolated game probe inspect the real interactive HUD. */
    public static InteractionGeometry interactionGeometry() { return geometry; }

    private static void drawProgress(GuiGraphicsExtractor g, HudRenderer.Bounds box, int w, double scale,
                                     MediaSnapshot media, long position, ClientConfig c, boolean preview, long now) {
        int left = 13, width = w - 26;
        boolean interactive = canInteract(c, preview) && media.available() && media.canSeek();
        HudRenderer.Bounds track = clippedBounds(box, left, 36, width, 10, scale);
        // Share the exact screen-space boundary with the transport row. Rounding
        // adjacent local rectangles separately would overlap at fractional scales.
        int trackBottom = c.music.showControls ? box.y() + (int)Math.floor(44 * scale) : Integer.MAX_VALUE;
        if (track != null && track.y() + track.height() > trackBottom)
            track = trackBottom > track.y() ? new HudRenderer.Bounds(track.x(), track.y(), track.width(), trackBottom - track.y()) : null;
        double mouseX = mouseX(), mouseY = mouseY();
        boolean trackHover = interactive && track != null && track.contains(mouseX, mouseY);
        double lift = motion.value("track-hover", trackHover ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(160));
        double progress = media.durationMs() > 0 ? Math.clamp((double) position / media.durationMs(), 0, 1) : 0;
        // During scrubbing the knob follows the pointer exactly; ordinary playback glides between observations.
        double amount = motion.value("progress", progress, now, c.animations && !preview && !seeking, RenderQuality.animationMillis(130));
        double centerX = left + width * amount, centerY = 41 - lift;
        double screenX = box.x() + centerX * scale, screenY = box.y() + centerY * scale;
        double hitRadius = Math.max(3, 3.5 * scale);
        boolean knobHover = interactive && mouseY < trackBottom && Math.hypot(mouseX - screenX, mouseY - screenY) <= hitRadius;
        double grow = motion.value("knob-hover", knobHover || seeking ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(160));
        double radius = 2.5 + 1.5 * grow;
        g.pose().pushMatrix();
        g.pose().translate(0, (float)-lift);
        HudStyle.progress(g, left, 40, width, (float)amount, HudStyle.BAR);
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate((float)centerX, (float)centerY);
        g.pose().scale((float)(radius / 3), (float)(radius / 3));
        UiDraw.rounded(g, -3, -3, 6, 6, 3, ThemeColors.icon(media.canSeek() || preview ? HudStyle.TEXT : HudStyle.FAINT));
        g.pose().popMatrix();
        if (interactive && track != null) {
            seekTrack = track;
            seekLeft = box.x() + left * scale;
            seekWidth = width * scale;
            seekBottom = trackBottom;
            knobX = screenX; knobY = screenY; knobHitRadius = hitRadius;
            renderedTrack = media.trackToken();
            seekDuration = media.durationMs();
        }
        long hoverPosition = -1;
        boolean showHint = trackHover || (interactive && seeking);
        seekHintVisibility = motion.value("seek-tooltip", showHint ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(160));
        if (showHint) {
            hoverPosition = positionAt(mouseX, box.x() + left * scale, width * scale, media.durationMs());
            int localX = (int)Math.round((mouseX - box.x()) / scale);
            int localY = (int)Math.round((mouseY - box.y()) / scale);
            lastSeekHint = new SeekHint(localX, localY + 9, time(hoverPosition));
        }
        if (seekHintVisibility > .01) seekHint = lastSeekHint;
        geometry = new InteractionGeometry(track, screenX, screenY, radius * scale, lift,
                radius / 2.5, hoverPosition, seeking);
    }

    private static void renderSeekHint(GuiGraphicsExtractor g, int width, int height) {
        if (seekHint == null) return;
        int tipWidth = HudStyle.labelWidth(seekHint.text()) + 10, tipHeight = 14;
        int x = Math.clamp(seekHint.x() - tipWidth / 2, 3, Math.max(3, width - tipWidth - 3));
        int y = hintY(height);
        g.pose().pushMatrix();
        g.pose().translate(0, (float)((1 - seekHintVisibility) * 2));
        UiDraw.rounded(g, x, y, tipWidth, tipHeight, 4, ThemeColors.surface(UiDraw.alpha(0x201B1F, (int)(245 * seekHintVisibility))));
        HudStyle.label(g, seekHint.text(), x + 5, y + 3, UiDraw.alpha(HudStyle.TEXT, (int)(255 * seekHintVisibility)), false);
        g.pose().popMatrix();
    }

    private static void control(GuiGraphicsExtractor g, HudRenderer.Bounds box, String command, int x,
                                 int y, int width, double scale, boolean active, boolean playing,
                                 boolean preview, ClientConfig c, long now) {
        boolean main = command.equals("toggle");
        HudRenderer.Bounds hit = clippedBounds(box, x, y, width, 22, scale);
        boolean hovered = active && canInteract(c, preview) && hit != null && hit.contains(mouseX(), mouseY());
        double hover = motion.value("control-" + command, hovered ? 1 : 0, now, c.animations && !preview, RenderQuality.animationMillis(170));
        Long pressed = pressedAt.get(command);
        double press = pressed == null || !c.animations ? 0 : Math.max(0, 1 - (now - pressed) / 170_000_000.);
        g.pose().pushMatrix();
        g.pose().translate(x + width / 2f, y + 11f - (float)(hover * 1.6));
        float size = (float)(1 + .055 * hover - .08 * press);
        g.pose().scale(size, size);
        g.pose().translate(-width / 2f, -11);
        if (main) UiDraw.rounded(g, 0, 0, width, 22, 5,
                ThemeColors.surface(active ? UiDraw.blend(0xFF302326, 0xFF4B3038, hover) : 0xFF1E191A));
        else if (hover > .001) UiDraw.rounded(g, 0, 0, width, 22, 5, UiDraw.alpha(c.accent, (int)(hover * 25)));
        int color = active ? (main ? HudStyle.TEXT : UiDraw.blend(HudStyle.MUTED, HudStyle.TEXT, hover)) : HudStyle.FAINT;
        UiIcons.draw(g, main ? (playing ? "pause" : "play") : command,
                width / 2 - 7, 4, 14, color);
        g.pose().popMatrix();
        if (active && !preview && hit != null) controls.put(command, hit);
    }

    private static HudRenderer.Bounds clippedBounds(HudRenderer.Bounds box, int x, int y, int width, int height, double scale) {
        var hit = HudLayout.clip(new HudLayout.Placement(box.x(), box.y(), box.width(), box.height(), scale),
                x, y, width, height);
        return hit == null ? null : new HudRenderer.Bounds(hit.x(), hit.y(), hit.width(), hit.height());
    }

    private static boolean canInteract(ClientConfig c, boolean preview) {
        return !displayTransition.holding() && cursorScreen(c, preview);
    }
    private static boolean cursorScreen(ClientConfig c, boolean preview) {
        var mc = Minecraft.getInstance();
        return !preview && !HudRenderer.hiddenInPauseMenu() && mc.player != null && !mc.gui.hud.isHidden() && mc.gui.screen() != null
                && !(mc.gui.screen() instanceof ru.bloodhelper.client.gui.HudEditorScreen)
                && !(mc.gui.screen() instanceof ru.bloodhelper.client.gui.BackgroundMenuScreen)
                && !mc.mouseHandler.isMouseGrabbed() && c.music.enabled
                && (!c.hudMenuEffects || mc.gui.screen() instanceof ChatScreen);
    }

    /** Other cursor screens render the live Island above their own widgets. Chat owns its HUD pass. */
    public static boolean screenOverlay() {
        return HudRenderer.screenOverlay() && cursorScreen(BloodHelperClient.config(), false)
                && !(Minecraft.getInstance().gui.screen() instanceof ChatScreen);
    }
    public static void renderScreen(GuiGraphicsExtractor g) {
        if (!screenOverlay()) return;
        g.nextStratum();
        render(g, BloodHelperClient.config(), false);
    }

    private static double mouseX() {
        var mc = Minecraft.getInstance();
        return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1., mc.getWindow().getScreenWidth());
    }
    private static double mouseY() {
        var mc = Minecraft.getInstance();
        return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1., mc.getWindow().getScreenHeight());
    }
    private static long positionAt(double x, double left, double width, long duration) {
        return Math.round(Math.clamp((x - left) / Math.max(.001, width), 0, 1) * duration);
    }

    public static boolean click(double x, double y, int button) {
        ClientConfig c = BloodHelperClient.config();
        if (!canInteract(c, false)) { clearControls(); cancelInteraction(); return false; }
        MediaSnapshot media = BloodHelperClient.media().snapshot();
        if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (!controlsExpanded) return openPlayer(x, y);
        if (c.music.showControls && favoriteButton != null && favoriteButton.contains(x, y)) {
            if (renderedFavoriteTrack.equals(media.trackToken()))
                BloodHelperClient.media().addFavorite(renderedFavoriteTrack);
            return true;
        }
        if (c.music.showControls && volumeButton != null && volumeButton.contains(x, y)) {
            cancelSeeking();
            volumeDrag.cancel();
            if (media.available() && media.canControlVolume() && renderedVolumeTarget.equals(media.volumeTargetToken()))
                volumeOpen = !volumeOpen;
            else volumeOpen = false;
            return true;
        }
        if (c.music.showControls && volumeOpen && volumeTrack != null && volumeTrack.contains(x, y)) {
            cancelSeeking();
            if (media.available() && media.canControlVolume() && renderedVolumeTarget.equals(media.volumeTargetToken())) {
                volumeDrag.begin(media.volumeTargetToken(), VolumeDrag.at(x, volumeLeft, volumeWidth));
                dispatchVolume(System.nanoTime(), false);
            }
            return true;
        }
        if (!media.available()) return openPlayer(x, y);
        if (c.music.showProgress && media.canSeek() && seekTrack != null
                && renderedTrack.equals(media.trackToken()) && (seekTrack.contains(x, y)
                || (y < seekBottom && Math.hypot(x - knobX, y - knobY) <= knobHitRadius))) {
            gestureTrack = media.trackToken();
            seeking = true;
            pendingRequest = 0;
            seekNoticeUntil = 0;
            seekPosition = positionAt(x, seekLeft, seekWidth, media.durationMs());
            volumeDrag.cancel();
            return true;
        }
        if (!c.music.showControls) return openPlayer(x, y);
        for (var entry : controls.entrySet()) if (entry.getValue().contains(x, y)) {
            pressedAt.put(entry.getKey(), System.nanoTime());
            cancelSeeking();
            volumeDrag.cancel();
            switch (entry.getKey()) {
                case "previous" -> BloodHelperClient.media().previous();
                case "next" -> BloodHelperClient.media().next();
                default -> BloodHelperClient.media().playPause();
            }
            return true;
        }
        return openPlayer(x, y);
    }
    private static boolean openPlayer(double x, double y) {
        if (lastIslandBounds == null || !lastIslandBounds.contains(x, y)) return false;
        cancelInteraction();
        var client = Minecraft.getInstance();
        client.gui.setScreen(new ru.bloodhelper.client.modules.MusicPlayerScreen(client.gui.screen()));
        return true;
    }


    public static boolean drag(double x, double y, int button) {
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && volumeDrag.active()) {
            if (!validVolumeGesture()) { volumeDrag.cancel(); return true; }
            volumeDrag.move(VolumeDrag.at(x, volumeLeft, volumeWidth));
            dispatchVolume(System.nanoTime(), false);
            return true;
        }
        if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !seeking) return false;
        if (!validGesture()) { cancelSeeking(); return true; }
        seekPosition = positionAt(x, seekLeft, seekWidth, seekDuration);
        return true;
    }

    /** Seeking commits once; volume flushes its last coalesced change on mouse-up. */
    public static boolean release(int button) {
        if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && volumeDrag.active()) {
            if (validVolumeGesture()) dispatchVolume(System.nanoTime(), true);
            volumeDrag.cancel();
            return true;
        }
        if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !seeking) return false;
        boolean valid = validGesture();
        seeking = false;
        if (valid) {
            pendingRequest = BloodHelperClient.media().seekTo(seekPosition, gestureTrack);
            pendingPosition = seekPosition;
            pendingSince = System.nanoTime();
            if (pendingRequest == 0) seekNoticeUntil = pendingSince + 2_500_000_000L;
        } else cancelSeeking();
        return true;
    }

    private static boolean validGesture() {
        var c = BloodHelperClient.config();
        var media = BloodHelperClient.media().snapshot();
        return canInteract(c, false) && controlsExpanded && c.music.showProgress && media.canSeek()
                && media.trackToken().equals(gestureTrack);
    }

    private static boolean validVolumeGesture() {
        var c = BloodHelperClient.config();
        var media = BloodHelperClient.media().snapshot();
        return volumeDrag.active() && volumeOpen && canInteract(c, false) && controlsExpanded && c.music.showControls
                && media.available() && media.canControlVolume() && volumeDrag.target().equals(media.volumeTargetToken());
    }

    private static void dispatchVolume(long now, boolean release) {
        if (!volumeDrag.active()) return;
        if (!validVolumeGesture()) { volumeDrag.cancel(); return; }
        double request = volumeDrag.request(now, release);
        if (Double.isFinite(request)
                && !BloodHelperClient.media().setVolume(request, volumeDrag.target())) volumeDrag.cancel();
    }

    public static boolean isSeeking() { return seeking; }
    public static boolean isAdjustingVolume() { return volumeDrag.active(); }
    public static boolean capturesScroll(double x, double y) {
        return seeking || volumeDrag.active() || (canInteract(BloodHelperClient.config(), false)
                && ((volumeButton != null && volumeButton.contains(x, y))
                    || (volumePane != null && volumePane.contains(x, y))));
    }
    private static void cancelSeeking() { seeking = false; pendingRequest = 0; gestureTrack = ""; }
    private static void cancelVolume() { volumeDrag.cancel(); volumeOpen = false; }
    public static void cancelInteraction() { cancelSeeking(); cancelVolume(); }
    public static void clearControls() {
        controls.clear(); seekTrack = null; seekHint = null; geometry = null; renderedTrack = "";
        volumeButton = null; volumeTrack = null; volumePane = null; volumeGeometry = null; renderedVolumeTarget = "";
        favoriteButton = null; favoriteGeometry = null; renderedFavoriteTrack = "";
    }
    public static void resetMotion() {
        displayTransition.clear(); retainedLyric = ""; retainedCountdown = 0; lyricRibbon.clear(); ribbonFrame = ru.bloodhelper.client.lyrics.LyricRibbon.Frame.empty(3);
        frameTime = 0; motion.reset(); pressedAt.clear(); seekNoticeUntil = 0; motionTrack = "";
        lastIslandBounds = null; controlsExpanded = false;
        lastSeekHint = null; seekHintVisibility = 0;
        volumeVisibility = 0; volumeHintVisibility = 0; volumeHint = "";
        marquees.clear(); waveFrame = 0; wavePhase = 0;
        cancelInteraction(); clearControls();
    }

    private static String time(long ms) {
        long seconds = Math.max(0, ms / 1000);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private static String mediaStatus() {
        return switch (BloodHelperClient.media().status()) {
            case "unsupported_os" -> HudStyle.tr("Плеер: Windows/Linux", "Player: Windows/Linux");
            case "starting" -> HudStyle.tr("Подключение…", "Connecting…");
            case "unavailable" -> HudStyle.tr("Плеер недоступен", "Player unavailable");
            default -> HudStyle.tr("Нет активного трека", "No active track");
        };
    }

    private static void updateCover(MediaSnapshot media) {
        if (coverRevision == media.revision()) return;
        coverRevision = media.revision();
        var textures = Minecraft.getInstance().getTextureManager();
        if (coverWidth > 0) textures.release(COVER);
        coverWidth = coverHeight = 0;
        byte[] artwork = media.artwork();
        if (artwork == null || artwork.length == 0) return;
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(artwork));
            if (image.getWidth() > 2048 || image.getHeight() > 2048) { image.close(); return; }
            coverWidth = image.getWidth();
            coverHeight = image.getHeight();
            textures.register(COVER, new DynamicTexture(() -> "BloodHelper music cover", image));
        } catch (Exception ignored) {
            coverWidth = coverHeight = 0;
        }
    }

    public static void releaseCover() {
        displayTransition.clear(); retainedLyric = ""; retainedCountdown = 0; lyricRibbon.clear(); ribbonFrame = ru.bloodhelper.client.lyrics.LyricRibbon.Frame.empty(3);
        if (coverWidth > 0) Minecraft.getInstance().getTextureManager().release(COVER);
        coverWidth = coverHeight = 0;
        coverRevision = Long.MIN_VALUE;
    }
}
