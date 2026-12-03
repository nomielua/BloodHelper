package ru.bloodhelper.client.modules;

import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.CrosshairSettings;

/** Replaces only the vanilla crosshair sprite; the vanilla attack indicator keeps rendering. */
public final class CrosshairRenderer {
    private static final Identifier PIXEL=Identifier.fromNamespaceAndPath("bloodhelper","crosshair_pixel");
    private static ShapeKey key;
    private static CrosshairPattern.Mask shape, border;
    private record ShapeKey(String mode,String preset,int size,int thickness,int gap,int dotSize,boolean dot,int outline,int grid,int[] pixels) {
        boolean matches(CrosshairSettings c) {
            return mode.equals(c.mode)&&preset.equals(c.preset)&&size==c.size&&thickness==c.thickness&&gap==c.gap
                    &&dotSize==c.dotSize&&dot==c.dot&&outline==c.outline&&grid==c.gridSize&&Arrays.equals(pixels,c.pixels);
        }
    }
    private CrosshairRenderer() {}
    public static boolean enabled(){return ru.bloodhelper.client.compat.OptionalMixinHooks.crosshair() && BloodHelperClient.config().crosshair.enabled;}
    public static boolean showInF5(){return enabled()&&ru.bloodhelper.client.compat.OptionalMixinHooks.crosshairPerspective()&&BloodHelperClient.config().crosshair.showInF5;}
    public static void render(GuiGraphicsExtractor g) {
        var mc=Minecraft.getInstance();
        // Called only inside Hud.extractCrosshair, after its isHidden check.
        if(mc.player==null)return;
        draw(g,g.guiWidth()/2,g.guiHeight()/2,BloodHelperClient.config().crosshair,0,false);
    }
    public static void draw(GuiGraphicsExtractor g,int cx,int cy,CrosshairSettings c,int previewTarget,boolean preview) {
        if(key==null||!key.matches(c)) {
            key=new ShapeKey(c.mode,c.preset,c.size,c.thickness,c.gap,c.dotSize,c.dot,c.outline,c.gridSize,c.pixels.clone());
            shape=CrosshairPattern.create(c);border=CrosshairPattern.outline(shape,c.outline);
        }
        int target=preview?previewTarget:target();
        int color=switch(c.colorMode){case "DYNAMIC"->target==1?c.enemyColor:target==2?c.friendlyColor:c.color;
            case "CHROMA"->java.awt.Color.HSBtoRGB((System.nanoTime()%6_000_000_000L)/6_000_000_000f,.8f,1);
            default->c.color;};
        if(c.outline>0)paint(g,border,cx,cy,c.scale,alpha(c.outlineColor,c.opacity),false);
        boolean invert=c.colorMode.equals("INVERT");
        paint(g,shape,cx,cy,c.scale,alpha(invert?0xFFFFFFFF:color,c.opacity),invert);
    }
    private static int target() {
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.hitResult instanceof EntityHitResult hit)||!(hit.getEntity() instanceof LivingEntity entity))return 0;
        if(mc.player.isAlliedTo(entity))return 2;
        return entity instanceof Player||entity instanceof Enemy?1:2;
    }
    private static int alpha(int color,double opacity){return (color&0xFFFFFF)|((int)Math.round((color>>>24)*opacity)<<24);}
    public static void paint(GuiGraphicsExtractor g,CrosshairPattern.Mask mask,int cx,int cy,double scale,int color,boolean invert) {
        int n=mask.size(); double center=n/2.0;
        for(int y=0;y<n;y++)for(int x=0;x<n;){
            if(!mask.at(x,y)){x++;continue;}
            int start=x;while(x<n&&mask.at(x,y))x++;
            int x0=(int)Math.round(cx+(start-center)*scale),x1=(int)Math.round(cx+(x-center)*scale);
            int y0=(int)Math.round(cy+(y-center)*scale),y1=(int)Math.round(cy+(y+1-center)*scale);
            if(x1<=x0||y1<=y0)continue;
            if(invert)g.blitSprite(RenderPipelines.CROSSHAIR,PIXEL,x0,y0,x1-x0,y1-y0,color);
            else g.fill(x0,y0,x1,y1,color);
        }
    }
}
