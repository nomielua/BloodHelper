package ru.bloodhelper.client.modules;

import java.util.Base64;
import java.util.List;
import ru.bloodhelper.client.config.CrosshairSettings;

/** Bounded bitmap geometry and a clipboard format; no Minecraft or rendering dependency. */
public final class CrosshairPattern {
    private CrosshairPattern() {}
    public static final List<String> PRESETS = List.of("PLUS", "DOT", "RING", "RING_DOT", "SQUARE", "DIAMOND", "X", "T", "BRACKETS", "CROSS_DOT", "CHEVRON", "STAR", "HEART", "SMILE");
    public record Mask(int size, boolean[] pixels) {
        public boolean at(int x, int y) { return x >= 0 && y >= 0 && x < size && y < size && pixels[y * size + x]; }
    }
    public static Mask create(CrosshairSettings s) {
        int n = s.mode.equals("CUSTOM") ? s.gridSize : 65;
        boolean[] bits = new boolean[n * n];
        if (s.mode.equals("CUSTOM")) {
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) bits[y*n+x] = (s.pixels[y] & (1 << x)) != 0;
            return new Mask(n, bits);
        }
        String preset = s.mode.equals("SIMPLE") ? "PLUS" : s.preset;
        int center = n / 2;
        double radius = Math.max(2, s.size), half = s.thickness / 2.0;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int dx = x-center, dy = y-center, ax = Math.abs(dx), ay = Math.abs(dy);
            boolean horizontal = dy >= -(s.thickness / 2) && dy < (s.thickness + 1) / 2;
            boolean vertical = dx >= -(s.thickness / 2) && dx < (s.thickness + 1) / 2;
            boolean arms = horizontal && ax > s.gap && ax <= s.gap+s.size || vertical && ay > s.gap && ay <= s.gap+s.size;
            boolean centerDot = dx >= -(s.dotSize / 2) && dx < (s.dotSize + 1) / 2 && dy >= -(s.dotSize / 2) && dy < (s.dotSize + 1) / 2;
            double distance = Math.hypot(dx,dy);
            boolean ring = Math.abs(distance-radius) < Math.max(.65, half);
            boolean pixel = switch (preset) {
                case "DOT" -> centerDot;
                case "RING" -> ring;
                case "RING_DOT" -> ring || centerDot;
                case "SQUARE" -> Math.max(ax,ay) <= radius && Math.max(ax,ay) > radius-s.thickness;
                case "DIAMOND" -> ax+ay <= radius && ax+ay > radius-s.thickness;
                case "X" -> ax <= radius && ay <= radius && Math.abs(ax-ay) < Math.max(1,half) && Math.max(ax,ay) > s.gap;
                case "T" -> arms && (dy >= 0 || horizontal);
                case "BRACKETS" -> ax <= radius && ay <= radius && (ax > radius-s.thickness || ay > radius-s.thickness && ax > radius/2);
                case "CROSS_DOT" -> arms || centerDot;
                case "CHEVRON" -> ay <= radius && dy <= 0 && Math.abs(ax+dy) < Math.max(1,half);
                case "STAR" -> (horizontal || vertical || Math.abs(ax-ay) < Math.max(1,half)) && distance <= radius;
                case "HEART" -> heart(dx/radius, dy/radius);
                case "SMILE" -> ring || dy == -(int)(radius/3) && ax == (int)(radius/3) || dy > 0 && distance < radius*.7 && distance > radius*.45;
                default -> arms;
            };
            bits[y*n+x] = pixel || s.dot && centerDot;
        }
        return new Mask(n, bits);
    }
    private static boolean heart(double x,double y) {
        double yy=-y+.15, value=x*x+yy*yy-1;
        return value*value*value-x*x*yy*yy*yy <= 0;
    }
    public static Mask outline(Mask source, int radius) {
        int n=source.size+radius*2; boolean[] out=new boolean[n*n];
        if (radius == 0) return new Mask(n,out);
        for (int y=0;y<source.size;y++) for (int x=0;x<source.size;x++) if (source.at(x,y))
            for(int dy=-radius;dy<=radius;dy++) for(int dx=-radius;dx<=radius;dx++) out[(y+radius+dy)*n+x+radius+dx]=true;
        for (int y=0;y<source.size;y++) for (int x=0;x<source.size;x++) if(source.at(x,y)) out[(y+radius)*n+x+radius]=false;
        return new Mask(n,out);
    }
    public static void editCurrent(CrosshairSettings s) {
        Mask old=create(s); int n=31; int[] rows=new int[n];
        for(int y=0;y<n;y++) for(int x=0;x<n;x++) if(old.at(x+(old.size-n)/2,y+(old.size-n)/2)) rows[y]|=1<<x;
        s.gridSize=n;s.pixels=rows;s.mode="CUSTOM";
    }
    public static void resize(CrosshairSettings s,int size) {
        int n=Math.clamp(size,3,31); int[] rows=new int[n]; int shift=(n-s.gridSize)/2;
        for(int y=0;y<s.gridSize;y++) for(int x=0;x<s.gridSize;x++)
            if ((s.pixels[y] & (1<<x))!=0 && x+shift>=0 && y+shift>=0 && x+shift<n && y+shift<n) rows[y+shift]|=1<<(x+shift);
        s.gridSize=n;s.pixels=rows;
    }
    public static String encode(CrosshairSettings s) {
        Mask m=create(s);
        // Trim empty borders symmetrically so simple crosshairs also fit in share codes.
        int n=m.size, trim=0;
        while(n-2*trim>3) {
            boolean empty=true; int end=n-1-trim;
            for(int i=trim;i<=end;i++) if(m.at(i,trim)||m.at(i,end)||m.at(trim,i)||m.at(end,i)) {empty=false;break;}
            if(!empty)break;trim++;
        }
        int size=n-2*trim;
        if(size>31) throw new IllegalArgumentException("Crosshair too large for a 31 x 31 drawing");
        byte[] data=new byte[1+(size*size+7)/8];data[0]=(byte)size;
        for(int y=0;y<size;y++) for(int x=0;x<size;x++) if(m.at(x+trim,y+trim)) {int bit=y*size+x;data[1+bit/8]|=(byte)(1<<(bit%8));}
        return "BHCH-1-"+Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }
    public static void decode(String code,CrosshairSettings target) {
        if(code==null||code.length()>256||!code.strip().matches("BHCH-1-[A-Za-z0-9_-]+")) throw new IllegalArgumentException("Expected BHCH-1 crosshair code");
        byte[] data=Base64.getUrlDecoder().decode(code.strip().substring(7));
        if(data.length<2)throw new IllegalArgumentException("Truncated crosshair code");
        int n=Byte.toUnsignedInt(data[0]);
        if(n<3||n>31||data.length!=1+(n*n+7)/8)throw new IllegalArgumentException("Invalid crosshair dimensions");
        int padding=(8-n*n%8)%8;
        if(padding>0&&(Byte.toUnsignedInt(data[data.length-1]) >>> (8-padding))!=0)throw new IllegalArgumentException("Invalid trailing pixels");
        int[] rows=new int[n];
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){int bit=y*n+x;if((data[1+bit/8]&(1<<(bit%8)))!=0)rows[y]|=1<<x;}
        target.gridSize=n;target.pixels=rows;target.mode="CUSTOM";
    }
}
