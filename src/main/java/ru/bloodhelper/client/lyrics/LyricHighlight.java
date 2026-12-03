package ru.bloodhelper.client.lyrics;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiDraw;

/** Clips the same shaped text run, preserving ligatures, spaces and Unicode combining marks. */
public final class LyricHighlight {
    private static long drawnWords;
    private LyricHighlight(){}
    public static void draw(GuiGraphicsExtractor g,CustomFont font,LyricLine line,String fragment,int offset,
                            float x,float y,float size,int color,long time) {
        int limit=offset+fragment.length();
        for(var word:line.words()) {
            if(word.startMs()>time)break;
            int begin=Math.max(offset,word.start()),end=Math.min(limit,word.end());
            if(end<=begin)continue;
            // Some enhanced LRC files supply the final word's onset but no ending.
            // Highlight that word on its actual onset instead of guessing a duration.
            double progress=word.endMs()==Long.MAX_VALUE?1:
                    Math.clamp((time-word.startMs())/(double)Math.max(1,word.endMs()-word.startMs()),0,1);
            float left=x+font.width(fragment.substring(0,begin-offset),size);
            float right=x+font.width(fragment.substring(0,end-offset),size);
            // Progress is measured over the complete timed fragment, including wrapped portions.
            float fullWidth=font.width(line.text().substring(word.start(),word.end()),size);
            float before=font.width(line.text().substring(word.start(),begin),size);
            float reveal=(float)(fullWidth*progress-before);
            right=Math.min(right,left+reveal);if(right<=left)continue;
            g.enableScissor((int)Math.floor(left),(int)Math.floor(y-3),(int)Math.ceil(right),(int)Math.ceil(y+size+5));
            font.drawRaw(g,fragment,x,y,size,color);g.disableScissor();drawnWords++;
        }
    }
    public static long drawnWords(){return drawnWords;}
}
