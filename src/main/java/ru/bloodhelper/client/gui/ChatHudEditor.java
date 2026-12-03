package ru.bloodhelper.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.hud.HudRenderer;
import ru.bloodhelper.client.hud.HudStyle;
import ru.bloodhelper.client.hud.MusicWidget;
import ru.bloodhelper.client.modules.CombatHudModule;

/** Per-chat-screen editing session. Moving HUD elements requires explicit opt-in. */
public final class ChatHudEditor {
    private final HudInteraction interaction=new HudInteraction();
    private final ru.bloodhelper.client.inventory.InventoryUiDrag panelDrag = new ru.bloodhelper.client.inventory.InventoryUiDrag();
    private final long opened=System.nanoTime();
    private long frame;
    private boolean editing = BloodHelperClient.config().hudEditor.showChatEditor && BloodHelperClient.config().hudEditor.chatEditingEnabled, toggleHeld;
    private double enabledMotion, hoverMotion;
    private HudRenderer.Bounds toggleBounds;

    public boolean isEditing() { syncVisibility(); return editing; }
    /** Exact last-rendered bounds, including the entrance animation. */
    public HudRenderer.Bounds toggleBounds() { syncVisibility(); return toggleBounds; }
    private void syncVisibility() {
        if (BloodHelperClient.config().hudEditor.showChatEditor) return;
        if (editing || toggleHeld || toggleBounds != null) resized();
        editing = false;
    }
    private boolean available() { var mc=Minecraft.getInstance();return mc.player!=null&&!mc.gui.hud.isHidden(); }
    public void render(GuiGraphicsExtractor g,int mouseX,int mouseY) {
        syncVisibility();
        if(!available()) { resized();return; }
        g.nextStratum();
        HudRenderer.renderChat(g);
        if (!BloodHelperClient.config().hudEditor.showChatEditor) return;
        if(editing) interaction.render(g,mouseX,mouseY,true);
        // The switch must stay visible and receive input ahead of any widget below it.
        g.nextStratum();
        drawToggle(g,mouseX,mouseY);

    }

    private void drawToggle(GuiGraphicsExtractor g,int mouseX,int mouseY) {
        var c=BloodHelperClient.config();
        long now=System.nanoTime();
        double dt=frame==0?0:Math.clamp((now-frame)/1e9,0,.1);
        frame=now;
        double blend=c.animations?1-Math.exp(-dt*22*(240/RenderQuality.animationMillis(240))):1;
        enabledMotion+=((editing?1:0)-enabledMotion)*blend;
        double enter=c.animations?1-Math.pow(1-Math.clamp((now-opened)/(RenderQuality.animationMillis(240)*1_000_000.),0,1),3):1;
        int opacity=(int)Math.round(255*enter);
        String message=CombatHudModule.combatLayout(c)
                ? HudStyle.tr("Редактор боевого HUD","Combat HUD editor")
                : HudStyle.tr("Редактор HUD","HUD editor");
        var font=CustomFont.medium();
        int width=Math.min(Math.max(90,g.guiWidth()-24),(int)Math.ceil(font.width(message,8))+42);
        int height=20;
        int x=(g.guiWidth()-width)/2;
        int y=Math.min(Math.max(0,g.guiHeight()-height-16),g.guiHeight()/2+Math.max(30, (int)Math.round(g.guiHeight()*.06))+(int)Math.round((1-enter)*7));
        x=c.hudEditor.chatPanel.x(x,g.guiWidth(),width);
        y=c.hudEditor.chatPanel.y(y,g.guiHeight(),height);
        toggleBounds=new HudRenderer.Bounds(x,y,width,height);
        boolean hovered=toggleBounds.contains(mouseX,mouseY);
        hoverMotion+=((hovered?1:0)-hoverMotion)*blend;
        int surface=ThemeColors.surface(0xFF24272E);
        int edge=UiDraw.blend(0xFF69707F,ThemeColors.icon(c.accent),hoverMotion*.5+enabledMotion*.25);
        if(RenderQuality.shadows())UiDraw.rounded(g,x,y+2,width,height,5,UiDraw.alpha(0,opacity/7));
        LiquidGlass.surfaceMenu(g,x,y,width,height,5,UiDraw.alpha(surface,(int)(opacity*.93)),c);
        if (!"OUTLINE".equals(c.surfaceStyle))
            UiDraw.outline(g,x,y,width,height,5,UiDraw.alpha(edge,(int)(opacity*(.35+hoverMotion*.15))));
        String label=font.ellipsize(message,8,Math.max(1,width-42));
        font.draw(g,label,x+8,y+(height-font.lineHeight(8))/2,8,UiDraw.alpha(HudStyle.TEXT,opacity));

        int switchX=x+width-29, switchY=y+4;
        int track=UiDraw.blend(0xFF30343D,c.accent,enabledMotion);
        int border=UiDraw.blend(0xFF5B626E,UiDraw.blend(c.accent,0xFF080A0E,.18),enabledMotion);
        UiDraw.border(g,switchX,switchY,22,12,6,UiDraw.alpha(track,opacity),UiDraw.alpha(border,opacity));
        double brightness=(.2126*((c.accent>>>16)&255)+.7152*((c.accent>>>8)&255)+.0722*(c.accent&255))/255.;
        int knob=UiDraw.blend(0xFFBAC0CB,brightness>.55?0xFF17202C:0xFFF7F8FA,enabledMotion);
        g.pose().pushMatrix();
        g.pose().translate((float)(switchX+6+enabledMotion*10),switchY+6);
        UiDraw.rounded(g,-4,-4,8,8,4,UiDraw.alpha(knob,opacity));
        g.pose().popMatrix();
    }

    public boolean click(MouseButtonEvent event) {
        syncVisibility();
        if(!available()) return false;
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && toggleBounds!=null && toggleBounds.contains(event.x(),event.y())) {
            interaction.finish();
            interaction.reset();
            MusicWidget.cancelInteraction();
            if (editing && event.x() < toggleBounds.x()+toggleBounds.width()-33) {
                panelDrag.begin(BloodHelperClient.config().hudEditor.chatPanel,event.x(),event.y(),
                        toggleBounds.x(),toggleBounds.y(),toggleBounds.width(),toggleBounds.height());
                return true;
            }
            editing=!editing;
            BloodHelperClient.config().hudEditor.chatEditingEnabled=editing;
            BloodHelperClient.saveConfig();
            toggleHeld=true;
            return true;
        }
        // Music transport, seeking and app volume work while layout editing is locked.
        return editing?interaction.click(event,true):(ru.bloodhelper.client.hud.WaypointsWidget.click(event.x(),event.y(),event.button()) || HudRenderer.clickMusic(event.x(),event.y(),event.button()));
    }
    public boolean drag(MouseButtonEvent event) {
        syncVisibility();
        if(!available()) { resized();return false; }
        if (panelDrag.active()) {
            var window=Minecraft.getInstance().getWindow();
            return panelDrag.move(event.x(),event.y(),window.getGuiScaledWidth(),window.getGuiScaledHeight());
        }
        if(toggleHeld && event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return true;
        if(MusicWidget.drag(event.x(),event.y(),event.button())) return true;
        var mc=Minecraft.getInstance();
        return editing && interaction.drag(event,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
    }
    public boolean release(MouseButtonEvent event) {
        syncVisibility();
        if (panelDrag.end()) { BloodHelperClient.saveConfig(); return true; }
        if(toggleHeld && event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) { toggleHeld=false;return true; }
        if(!available()) { resized();return false; }
        return MusicWidget.release(event.button()) || (editing && interaction.release(event));
    }
    public boolean scroll(double x,double y,double amount) {
        syncVisibility();
        if(!available()) return false;
        if(toggleBounds!=null && toggleBounds.contains(x,y)) return true;
        return MusicWidget.capturesScroll(x,y) || (editing && interaction.scroll(x,y,amount));
    }
    public boolean keyPressed(KeyEvent event) { syncVisibility(); return available() && editing && interaction.keyPressed(event,true); }
    /** Rebind callbacks for the same resized ChatScreen without enabling a new session. */
    public void resized() {
        interaction.finish();
        interaction.reset();
        MusicWidget.cancelInteraction();
        toggleHeld=false;
        toggleBounds=null;
        if (panelDrag.end()) BloodHelperClient.saveConfig();
        frame=0;
    }
    public void close() { resized();editing=false;enabledMotion=0;hoverMotion=0; }
}
