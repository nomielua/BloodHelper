package ru.bloodhelper.client.gui;

import ru.bloodhelper.client.config.ClientConfig;

/** Aspect-preserving resize in screen coordinates with the opposite edge anchored. */
public final class HudResize {
    public record Result(double x,double y,double width,double height,double scale) {}
    private HudResize() {}
    public static Result resize(double x,double y,double width,double height,double scale,int edges,
                                double dx,double dy,int screenWidth,int screenHeight) {
        boolean left=(edges&1)!=0,right=(edges&2)!=0,top=(edges&4)!=0,bottom=(edges&8)!=0;
        boolean horizontal=left||right,vertical=top||bottom;
        double dw=left?-dx:dx,dh=top?-dy:dy;
        double ratio=horizontal&&vertical?1+(dw*width+dh*height)/(width*width+height*height)
                :horizontal?1+dw/Math.max(1,width):1+dh/Math.max(1,height);
        double target=Math.clamp(scale*ratio,ClientConfig.MIN_HUD_SCALE,ClientConfig.MAX_HUD_SCALE);
        ratio=target/scale;
        double availableW=left?x+width:right?screenWidth-x:2*Math.min(x+width/2,screenWidth-x-width/2);
        double availableH=top?y+height:bottom?screenHeight-y:2*Math.min(y+height/2,screenHeight-y-height/2);
        double fit=Math.min(availableW/Math.max(1,width),availableH/Math.max(1,height));
        ratio=Math.max(ClientConfig.MIN_HUD_SCALE/scale,Math.min(ratio,fit));
        double w=width*ratio,h=height*ratio;
        return new Result(left?x+width-w:right?x:x+(width-w)/2,
                top?y+height-h:bottom?y:y+(height-h)/2,w,h,Math.clamp(scale*ratio,ClientConfig.MIN_HUD_SCALE,ClientConfig.MAX_HUD_SCALE));
    }
}
