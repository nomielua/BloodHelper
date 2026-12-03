package ru.bloodhelper.client.gui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import ru.bloodhelper.client.BloodHelperClient;
/** Vanilla GUI integration. Reuses the same capture and never runs beside external ReGlass. */
public final class ReGlassGui {
    private static boolean inside;
    private static Object containerFrame;
    private static long draws, slots, buttons, chatPanels;
    private ReGlassGui() {}
    public static boolean active() { return EmbeddedReGlass.active() && BloodHelperClient.config().reglassFullGui; }
    public static int labelColor(int color) {
        int rgb=color&0xFFFFFF;
        return active() && containerFrame != null && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>
                && (rgb==0x404040 || rgb==0x555555) ? 0xFFE8EDF7 : color;
    }
    public static long draws() { return draws; }
    public static long slots() { return slots; }
    public static long buttons() { return buttons; }
    public static long chatPanels() { return chatPanels; }
    public static boolean containerReady(GuiGraphicsExtractor g) { return active() && containerFrame==g; }
    public static void beginContainer() { containerFrame = null; }
    public static boolean panel(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int tint) {
        if (inside || !active() || w<=0 || h<=0) return false;
        inside=true;
        try {
            if (!EmbeddedReGlass.draw(g,x,y,w,h,radius,tint)) return false;
            UiDraw.outline(g,x,y,w,h,radius,0x407F91AE);
            draws++;
            return true;
        } finally { inside=false; }
    }
    public static boolean sprite(GuiGraphicsExtractor g,Identifier id,int x,int y,int w,int h,int color) {
        if (inside || !active() || !id.getNamespace().equals("minecraft") || color>>>24==0) return false;
        String p=id.getPath();
        if ((!ReGlassGuiRules.sprite(p) && !ReGlassGuiRules.outline(p))
                || ReGlassResources.customContainer() || !ReGlassResources.vanillaSprite(id)) return false;
        if (ReGlassGuiRules.outline(p) && LiquidGlass.hasCurrentSnapshot()) {
            inside=true;
            try { UiDraw.outline(g,x,y,w,h,Math.min(5,h/2),p.equals("tooltip/frame")?0x709CB2D6:0xFFF0F5FF); }
            finally { inside=false; }
            return true;
        }
        if (!ReGlassGuiRules.sprite(p)) return false;
        boolean bright=p.contains("highlighted") || p.endsWith("selected") && !p.contains("unselected");
        int tint=p.contains("disabled")?0xBF161A22:bright?0xFF46536C:0xE3262D3B;
        if (!panel(g,x,y,w,h,Math.min(6,h/2),UiDraw.alpha(tint,(tint>>>24)*(color>>>24)/255))) return false;
        if (p.equals("widget/button") || p.startsWith("widget/button_")) buttons++;
        inside=true;
        try { icon(g,p,x,y,w,h,p.contains("disabled")?0xFF8B92A1:0xFFE8EDF7); }
        finally { inside=false; }
        return true;
    }
    private static void icon(GuiGraphicsExtractor g,String p,int x,int y,int w,int h,int color) {
        int u=Math.max(1,Math.min(w,h)/20),cx=x+w/2,cy=y+h/2;
        if (p.startsWith("widget/checkbox") && p.contains("selected")) {
            for(int i=0;i<3;i++) g.fill(cx+(i-4)*u,cy+i*u,cx+(i-2)*u,cy+(i+2)*u,color);
            for(int i=0;i<6;i++) g.fill(cx+(i-2)*u,cy+(2-i)*u,cx+i*u,cy+(4-i)*u,color);
        } else if (p.startsWith("widget/locked_button") || p.startsWith("widget/unlocked_button")) {
            UiDraw.roundedSolid(g,cx-4*u,cy,8*u,6*u,2*u,color);
            g.fill(cx-3*u,cy-5*u,cx-u,cy+u,color);
            g.fill(cx-3*u,cy-6*u,cx+3*u,cy-4*u,color);
            g.fill(cx+u,cy-5*u,cx+3*u,cy+(p.startsWith("widget/unlocked")?-2:1)*u,color);
            g.fill(cx,cy+2*u,cx+u,cy+4*u,0xFF293447);
        } else if (p.startsWith("widget/cross_button")) {
            for(int i=-3;i<=3;i++) {g.fill(cx+i*u,cy+i*u,cx+(i+2)*u,cy+(i+2)*u,color);g.fill(cx+i*u,cy-i*u,cx+(i+2)*u,cy+(2-i)*u,color);}
        } else if (p.startsWith("widget/page_forward") || p.startsWith("widget/page_backward")) {
            int sign=p.startsWith("widget/page_forward")?1:-1;
            for(int i=-3;i<=3;i++) {int dx=sign*(2-Math.abs(i));g.fill(cx+dx*u,cy+i*u,cx+(dx+2)*u,cy+(i+2)*u,color);}
        }
    }
    public static boolean texture(GuiGraphicsExtractor g,Identifier id,int x,int y,int w,int h) {
        if (inside || !active() || !id.getNamespace().equals("minecraft") || !ReGlassGuiRules.container(id.getPath(),w,h)) return false;
        if (ReGlassResources.customContainer() || !ReGlassResources.vanillaTexture(id)) { containerFrame = null; return false; }
        if (!panel(g,x,y,w,h,9,0xF0252C39)) return false;
        containerFrame=g;
        return true;
    }
    public static boolean fill(GuiGraphicsExtractor g,int x1,int y1,int x2,int y2,int color) {
        if (inside || !active() || ReGlassChatContext.drawing() && !BloodHelperClient.config().reglassChatMessages) return false;
        var screen=Minecraft.getInstance().gui.screen();
        if (screen!=null && screen.getClass().getName().startsWith("ru.bloodhelper.")) return false;
        if (screen instanceof AbstractContainerScreen<?> && !containerReady(g)) return false;
        int x=Math.min(x1,x2),y=Math.min(y1,y2),w=Math.abs(x2-x1),h=Math.abs(y2-y1);
        boolean drawn = ReGlassGuiRules.background(w,h,color) && panel(g,x,y,w,h,Math.min(4,h/2),UiDraw.alpha(0x202734,color>>>24));
        if (drawn && ReGlassChatContext.drawing()) chatPanels++;
        return drawn;
    }
    public static void slot(GuiGraphicsExtractor g,net.minecraft.world.inventory.Slot slot) {
        if (!containerReady(g)) return;
        if (slot.hasItem() && slot.getItem().has(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA)) return;
        int x = slot.x, y = slot.y;
        inside=true;
        try { UiDraw.roundedSolid(g,x-1,y-1,18,18,3,0x58202A3A); UiDraw.outline(g,x-1,y-1,18,18,3,0x487F91AE); slots++; }
        finally { inside=false; }
    }
}
