package ru.bloodhelper.client.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiDraw;

/** World geometry is drawn before HUD; only compact labels use the GUI atlas. */
public final class WorldOverlay {
    private static int labels;
    private static final int LABEL_LIMIT=16;
    private static final java.util.List<int[]> occupied = new java.util.ArrayList<>();
    private WorldOverlay() {}
    public static void begin() {
        labels=0;occupied.clear();
        occupied.addAll(ru.bloodhelper.client.lyrics.KineticLyricsRenderer.renderedBounds());
        for(var b:ru.bloodhelper.client.hud.HudRenderer.bounds().values())
            occupied.add(new int[]{b.x()-2,b.y()-2,b.width()+4,b.height()+4});
    }
    public static int labels() {return labels;}
    public static int segments() {return WorldGeometry.drawnLines()+WorldGeometry.drawnRings();}
    public record Label(Vec3 at,String text,int color) {}
    private static final java.util.List<WorldGeometry.Line> lines=new java.util.ArrayList<>();
    private static final java.util.List<WorldGeometry.Ring> rings=new java.util.ArrayList<>();
    private static final java.util.List<Label> pendingLabels=new java.util.ArrayList<>();
    public static void extract() {lines.clear();rings.clear();pendingLabels.clear();}
    public static void line(Vec3 a,Vec3 b,int color,float thickness) {
        if(lines.size()<2048 && a.distanceToSqr(b)>1e-8)lines.add(new WorldGeometry.Line(a,b,color,thickness));
    }
    public static void ring(Vec3 center,double radius,int color) {
        if(rings.size()<128 && Double.isFinite(radius)&&radius>0)rings.add(new WorldGeometry.Ring(center,radius,color));
    }
    public static void box(AABB b,int color) {
        for(int axis=0;axis<3;axis++)for(int u=0;u<2;u++)for(int v=0;v<2;v++) {
            double[] low={b.minX,b.minY,b.minZ},high={b.maxX,b.maxY,b.maxZ};
            int a=(axis+1)%3,c=(axis+2)%3;double[] from=low.clone(),to=low.clone();
            from[a]=to[a]=u==0?low[a]:high[a];from[c]=to[c]=v==0?low[c]:high[c];to[axis]=high[axis];
            line(new Vec3(from[0],from[1],from[2]),new Vec3(to[0],to[1],to[2]),color,1.6f);
        }
    }
    public static void label(Vec3 at,String text,int color) {
        if(pendingLabels.size()<64)pendingLabels.add(new Label(at,text,color));
    }
    public static void drawWorld() { WorldGeometry.draw(lines,rings); }
    public static void drawLabels(GuiGraphicsExtractor g) {
        begin();
        for(var label:pendingLabels)label(g,label.at,label.text,label.color);
    }
    public static void label(GuiGraphicsExtractor g,Vec3 at,String text,int color) {
        if(labels>=LABEL_LIMIT || !WorldProjection.visible(at))return;
        var p=WorldProjection.project(at);if(p==null)return;
        var settings=BloodHelperClient.config().legendaryVisuals;
        float size=(float)(10*settings.labelScale);var font=CustomFont.medium();
        text=font.ellipsize(text,size,160);if(text.isEmpty())return;
        int w=(int)Math.ceil(font.width(text,size))+12,h=(int)Math.ceil(size)+8;
        int x=Math.round(p.x()-w/2f),y=Math.round(p.y()-h-4);
        int sw=Minecraft.getInstance().getWindow().getGuiScaledWidth(),sh=Minecraft.getInstance().getWindow().getGuiScaledHeight();
        if(x<2||x+w>sw-2||y<2||y+h>sh-2)return;
        for(int attempt=0;attempt<6;attempt++) {
            boolean collision=false;
            for(var r:occupied)if(x<r[0]+r[2]+2&&x+w+2>r[0]&&y<r[1]+r[3]+2&&y+h+2>r[1]){collision=true;break;}
            if(!collision)break;
            y-=h+3;if(y<2||attempt==5)return;
        }
        occupied.add(new int[]{x,y,w,h});
        int opacity=color>>>24;
        UiDraw.rounded(g,x,y,w,h,5,UiDraw.alpha(0x12151C,(int)(opacity*.72)));
        UiDraw.rounded(g,x+3,y+4,2,h-8,1,color);
        font.drawRaw(g,text,x+8,y+3,size,UiDraw.alpha(UiDraw.blend(color,0xFFFFFFFF,.65),opacity));labels++;
    }
}
