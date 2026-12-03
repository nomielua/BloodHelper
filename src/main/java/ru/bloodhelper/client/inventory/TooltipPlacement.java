package ru.bloodhelper.client.inventory;

/** Keeps the complete tooltip, including its twelve-pixel background, clear of a movable hint. */
public final class TooltipPlacement {
    public record Point(int x, int y) {}
    private TooltipPlacement() {}
    public static Point avoid(int x, int y, int width, int height, int screenWidth, int screenHeight,
                              int mouseX, int mouseY, int hintX, int hintY, int hintWidth, int hintHeight) {
        int maxX = Math.max(12, screenWidth - width - 12), maxY = Math.max(12, screenHeight - height - 12);
        x = Math.clamp(x, 12, maxX); y = Math.clamp(y, 12, maxY);
        if (overlap(x-12, y-12, width+24, height+24, hintX, hintY, hintWidth, hintHeight) == 0) return new Point(x,y);
        int[] xs = {x, hintX-width-16, hintX+hintWidth+16, 12, maxX};
        int[] ys = {y, hintY-height-16, hintY+hintHeight+16, 12, maxY};
        Point best = new Point(x,y); long bestOverlap = Long.MAX_VALUE, bestScore = Long.MAX_VALUE;
        for (int cx : xs) for (int cy : ys) {
            int px = Math.clamp(cx, 12, maxX), py = Math.clamp(cy, 12, maxY);
            long area = overlap(px-12,py-12,width+24,height+24,hintX,hintY,hintWidth,hintHeight);
            long cursor = overlap(px-12,py-12,width+24,height+24,mouseX-2,mouseY-2,5,5);
            long distance = (long)(px-x)*(px-x)+(long)(py-y)*(py-y);
            // A one-pixel cursor intersection must not move a long tooltip to the far side
            // of the inventory. Prefer the nearest non-overlapping placement, with only a
            // modest penalty for covering the cursor; clipping and hint overlap still win.
            long score = distance + (cursor == 0 ? 0 : 24L * 24L);
            if (area < bestOverlap || area == bestOverlap && score < bestScore) {
                best = new Point(px,py); bestOverlap = area; bestScore = score;
            }
        }
        return best;
    }
    private static long overlap(int x,int y,int w,int h,int bx,int by,int bw,int bh) {
        return (long)Math.max(0,Math.min(x+w,bx+bw)-Math.max(x,bx))*Math.max(0,Math.min(y+h,by+bh)-Math.max(y,by));
    }
}
