package ru.bloodhelper.client.inventory;

/** Keeps custom inventory controls clear of vanilla's compact or full effect column. */
public final class InventoryOverlayPlacement {
    public record Point(int x,int y) {}
    private record Rect(int x,int y,int w,int h) {
        long overlap(Rect other) {
            return (long)Math.max(0,Math.min(x+w,other.x+other.w)-Math.max(x,other.x))
                    *Math.max(0,Math.min(y+h,other.y+other.h)-Math.max(y,other.y));
        }
    }
    private InventoryOverlayPlacement() {}
    public static Point avoidEffects(int x,int y,int w,int h,int screenW,int screenH,
                                      int left,int top,int bodyW,int bodyH,int count) {
        int maxX=Math.max(2,screenW-w-2),maxY=Math.max(2,screenH-h-2);
        x=Math.clamp(x,2,maxX);y=Math.clamp(y,2,maxY);
        int effectX=left+bodyW+2,room=screenW-effectX;
        if(count<=0 || room<32) return new Point(x,y);
        int effectH=count<=5?count*33:132+32;
        var effects=new Rect(effectX-3,top-3,(room>=120?room-7:32)+6,effectH+6);
        var wanted=new Rect(x,y,w,h);
        if(wanted.overlap(effects)==0) return new Point(x,y);
        var body=new Rect(left-3,top-30,bodyW+6,bodyH+60); // Include Creative tabs.
        int[] xs={x,effects.x-w-5,effects.x+effects.w+5,left-w-6,left+bodyW+6,2,maxX};
        int[] ys={y,effects.y+effects.h+5,effects.y-h-5,top+bodyH+32,top-h-32,2,maxY};
        Point best=new Point(x,y);long bestEffects=Long.MAX_VALUE,bestBody=Long.MAX_VALUE,bestDistance=Long.MAX_VALUE;
        for(int candidateY:ys)for(int candidateX:xs){
            int px=Math.clamp(candidateX,2,maxX),py=Math.clamp(candidateY,2,maxY);
            var candidate=new Rect(px,py,w,h);
            long effectOverlap=candidate.overlap(effects),bodyOverlap=candidate.overlap(body);
            long distance=(long)(px-x)*(px-x)+(long)(py-y)*(py-y);
            if(effectOverlap<bestEffects || effectOverlap==bestEffects && (bodyOverlap<bestBody
                    || bodyOverlap==bestBody && distance<bestDistance)) {
                best=new Point(px,py);bestEffects=effectOverlap;bestBody=bodyOverlap;bestDistance=distance;
            }
        }
        return best;
    }
}
