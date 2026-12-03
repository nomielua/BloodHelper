package ru.bloodhelper.client.gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.BloodHelperClient;
/** Embedded ReGlass optics. Shares BloodHelper's capture and is disabled unconditionally by an external ReGlass mod. */
public final class EmbeddedReGlass {
    private static long draws;
    private EmbeddedReGlass() {}
    public static boolean active() {
        if (ReGlassCompat.installed()) return false;
        var config = BloodHelperClient.config();
        return config.reglassEnabled && "LIQUID_GLASS".equals(config.surfaceStyle);
    }
    public static long draws() { return draws; }
    static void recordDraw() { draws++; }
    public static boolean draw(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int color) {
        if (!active()) return false;
        var c=BloodHelperClient.config();
        return LiquidGlass.draw(g,x,y,w,h,radius,color,c.glassBlur,c.glassRefraction);
    }
}
