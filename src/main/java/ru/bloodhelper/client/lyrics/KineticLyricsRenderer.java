package ru.bloodhelper.client.lyrics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.music.MediaService;
import ru.bloodhelper.client.visuals.WorldProjection;

/** World-anchored words rendered with BloodHelper's atlas, sharing the Island's lyric clock.
 * Word reveal/scatter presentation adapted from Evolution (Minions_), with permission reported
 * by the project owner. See docs/licenses/README_Evolution.md. */
public final class KineticLyricsRenderer {
    private record Word(String text, Vec3 anchor, long reveal, float height, long born) {}
    private record Fading(Word word, long at) {}
    private final LyricsService lyrics;
    private final MediaService media;
    private final Supplier<ClientConfig> config;
    private final List<Word> words = new ArrayList<>();
    private final List<ru.bloodhelper.client.visuals.WorldGeometry.Text> meshText=new ArrayList<>();
    private final List<Fading> fading = new ArrayList<>();
    private String track = "", content = "";
    private Object level;
    private int index = -1;
    private long previousTime = Long.MIN_VALUE;
    private boolean split;
    private static int renderedWords;
    private static final List<int[]> renderedBounds=new ArrayList<>();
    public static List<int[]> renderedBounds() { return List.copyOf(renderedBounds); }
    public static int renderedWords() { return renderedWords; }
    private KineticLyricsRenderer(LyricsService lyrics, MediaService media, Supplier<ClientConfig> config) {
        this.lyrics=lyrics; this.media=media; this.config=config;
    }
    public static void register(LyricsService lyrics, MediaService media, Supplier<ClientConfig> config) {
        var renderer = new KineticLyricsRenderer(lyrics,media,config);
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_MAIN.register(context->renderer.render());
    }
    private void clear() { words.clear(); fading.clear(); index=-1; previousTime=Long.MIN_VALUE; content=""; }
    private void render() {
        meshText.clear();
        renderedWords=0; renderedBounds.clear();
        var mc=Minecraft.getInstance(); var c=config.get(); var p=c.music;
        if (!p.enabled || !("WORLD".equals(p.lyricsMode)||"BOTH".equals(p.lyricsMode))
                || mc.level==null || mc.player==null || mc.gui.hud.isHidden()) { clear(); return; }
        // Inventory/pause/menu never receives floating labels above its content.
        if (mc.gui.screen()!=null || !WorldProjection.valid()) return;
        var snapshot=media.snapshot(); if(!snapshot.available()) {clear();return;}
        long playback=snapshot.playbackPosition();
        long time=playback+lyrics.offsetMs(p), now=System.nanoTime()/1_000_000L;
        if (level!=mc.level || !track.equals(lyrics.trackKey()) || split!=p.splitLyrics
                || previousTime!=Long.MIN_VALUE && (time<previousTime-400 || time>previousTime+1800)) clear();
        level=mc.level; track=lyrics.trackKey(); split=p.splitLyrics; previousTime=time;
        var active=lyrics.current(playback,p);
        int next=active==null?-1:active.index();
        String text=active==null?"":active.line().text();
        if(next!=index || !text.equals(content)) {
            for(var w:words) if(w.reveal<=time) fading.add(new Fading(w,now));
            words.clear(); index=next; content=text;
            if(active!=null) spawn(active,p,now);
        }
        fading.removeIf(f -> now-f.at>=500);
        while(fading.size()>96) fading.removeFirst();
        for(var w:words) if(time>=w.reveal) draw(w,time,now,1,c,true);
        for(var f:fading) draw(f.word,time,now,1-(now-f.at)/500.0,c,false);
        ru.bloodhelper.client.visuals.WorldGeometry.text(meshText);
    }
    private void spawn(LyricsService.ActiveLine active, ClientConfig.MusicSettings p, long now) {
        var mc=Minecraft.getInstance();
        var font=CustomFont.medium(); float height=(float)(.36*p.lyricSize);
        float gap=height*.28f, maxWidth=(float)Math.min(p.lyricDistance*.95,10);
        var cues=WorldLyricWords.cues(active.line(),active.endMs(),p.splitLyrics);
        // Bound rows and text length; whole-line mode still wraps long lyrics instead of clipping the viewport.
        var rows=new ArrayList<List<WorldLyricWords.Cue>>(); var row=new ArrayList<WorldLyricWords.Cue>(); float width=0;
        for(var cue:cues) {
            for(String part:font.wrap(cue.text(),32,maxWidth/height*32)) {
                float w=font.width(part,32)/32*height;
                if(!row.isEmpty() && width+w+gap>maxWidth) { rows.add(row); row=new ArrayList<>(); width=0; }
                row.add(new WorldLyricWords.Cue(part,cue.reveal())); width+=w+gap;
            }
        }
        if(!row.isEmpty())rows.add(row);
        Random random=new Random(active.line().text().hashCode()*31L+active.index());
        int rowCount=Math.min(p.lyricLines,rows.size());
        for(int r=0;r<rowCount;r++) {
            row= new ArrayList<>(rows.get(r)); width=0;
            for(var cue:row)width+=font.width(cue.text(),32)/32*height+gap;
            float x=-(width-gap)/2;
            for(var cue:row) {
                float w=font.width(cue.text(),32)/32*height;
                double jitter=(random.nextDouble()-.5)*height*.25*(p.lyricSpread/65);
                var local=new Vector3d(x+w/2,(rowCount-1)*height*.65-r*height*1.3+jitter+.3,-p.lyricDistance)
                        .rotate(new org.joml.Quaterniond(WorldProjection.rotation()));
                Vec3 origin=WorldProjection.camera(), displacement=new Vec3(local.x,local.y,local.z);
                var hit=mc.level.clip(new ClipContext(origin,origin.add(displacement),ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
                double fraction=hit.getType()==HitResult.Type.MISS?1:KineticLyricsLayout.visibleFraction(displacement.length(),hit.getLocation().distanceTo(origin));
                words.add(new Word(cue.text(),origin.add(displacement.scale(fraction)),cue.reveal(),height*(float)fraction,now));
                x+=w+gap;
            }
        }
    }
    private void draw(Word w,long time,long now,double fade,ClientConfig c,boolean current) {
        var p=c.music;
        double appear=c.animations ? Math.clamp((time-w.reveal)/280.0,0,1) : 1;
        // A paused track or a late provider response must still produce visible text immediately.
        if(!media.snapshot().playing() || time-w.reveal>280)appear=1;
        double ease=1-Math.pow(1-appear,3), alpha=ease*fade;
        if(alpha<.02)return;
        Vec3 anchor=w.anchor.add(0,(1-fade)*p.lyricFloat,0);
        var point=WorldProjection.projectUnbounded(anchor);if(point==null)return;
        float px=WorldProjection.pixelHeight(anchor,w.height);
        if(!Float.isFinite(px)||px<3)return;
        float originalPx=px;
        px=Math.min(px,60);
        if("POP".equals(p.lyricAnimation))px*=.75f+.25f*(float)ease;
        var font=CustomFont.medium(); float scale=px/32;
        String text=w.text;
        if("TYPEWRITER".equals(p.lyricAnimation) && appear<1) {
            int chars=Math.max(1,(int)Math.ceil(text.codePointCount(0,text.length())*appear));
            text=text.substring(0,text.offsetByCodePoints(0,chars));
        }
        float width=font.width(text,32), y=-16;
        int color="WHITE".equals(p.lyricColor)?0xFFFFFFFF:UiDraw.blend(c.accent,0xFFFFFFFF,current?.55:.8);
        if("GRADIENT".equals(p.lyricColor))color=UiDraw.blend(c.accent,0xFFFFFFFF,.3+.65*appear);
        float height=w.height*(px/originalPx);
        float slide="SLIDE".equals(p.lyricAnimation)?(float)(-.375*(1-ease)):0;
        if(p.lyricShadow)meshText.add(new ru.bloodhelper.client.visuals.WorldGeometry.Text(anchor,text,height,UiDraw.alpha(0,(int)(185*alpha)),slide+.044f,.05f));
        if(p.lyricGlow && ru.bloodhelper.client.gui.RenderQuality.shadows()) {
            int glow=UiDraw.alpha(c.accent,(int)(32*alpha));
            meshText.add(new ru.bloodhelper.client.visuals.WorldGeometry.Text(anchor,text,height,glow,slide-.031f,0));
            meshText.add(new ru.bloodhelper.client.visuals.WorldGeometry.Text(anchor,text,height,glow,slide+.031f,0));
        }
        meshText.add(new ru.bloodhelper.client.visuals.WorldGeometry.Text(anchor,text,height,UiDraw.alpha(color,(int)(255*alpha)),slide,0));
        renderedWords++;
        renderedBounds.add(new int[]{(int)(point.x()-width*scale/2)-2,(int)(point.y()-16*scale)-2,(int)(width*scale)+4,(int)(32*scale)+4});

    }
}
