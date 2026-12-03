package ru.bloodhelper.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.CombatHudSettings;
import ru.bloodhelper.client.config.HudEditorSettings;
import ru.bloodhelper.client.hud.HudRenderer;
import ru.bloodhelper.client.hud.HudWidgets;
import ru.bloodhelper.client.modules.CombatHudModule;

/** Shared gestures, selection and session-local history for the dedicated editor and chat. */
public final class HudInteraction {
    private static final int LEFT=1, RIGHT=2, TOP=4, BOTTOM=8;
    private final LinkedHashSet<String> selection = new LinkedHashSet<>();
    private final HudEditHistory<Map<String, Pose>> history = new HudEditHistory<>(50);
    private ClientConfig context;
    private Object combatSettings, editorSettings;
    private boolean combat;
    private String contextArmorLayout, contextItemLayout;
    private List<String> contextItems = List.of();
    private int contextWidth, contextHeight;
    private Drag drag;
    private Marquee marquee;
    private List<HudSnap.Guide> guides = List.of();
    private record Pose(double x, double y, double scale, String alignment, boolean bottom, boolean locked, HudWidgets.Activation activation,
                        ru.bloodhelper.client.config.HudEdgeAnchor anchor) { }
    private record Drag(String key, Map<String,HudRenderer.Bounds> boxes, HudSnap.Box group,
                        Map<String,Pose> before, Map<String,ClientConfig.HudPosition> targets, double x, double y, int edges) { }
    private record Marquee(double x, double y, double endX, double endY, Set<String> before) { }

    public String selected() { return selection.isEmpty() ? null : selection.iterator().next(); }
    public Set<String> selectedKeys() { return Collections.unmodifiableSet(selection); }
    public int selectedCount() { return selection.size(); }
    public boolean active() { return drag != null || marquee != null; }
    public boolean canUndo() { return history.canUndo(); }
    public boolean canRedo() { return history.canRedo(); }
    public boolean allSelectedLocked() { if(selection.isEmpty())return false;for(var key:selection)if(!locked(key))return false;return true; }
    public boolean locked(String key) { return BloodHelperClient.config().hudEditor.locks(CombatHudModule.combatLayout(BloodHelperClient.config())).contains(key); }
    public void reset() { cancel(); selection.clear(); history.clear(); context=null; contextItems=List.of(); }

    public String widgetAt(double x, double y) {
        String found=null;
        // Bounds preserve draw order. Last match is the uppermost widget, without copying the map each frame.
        for (var entry:HudRenderer.bounds().entrySet()) {
            var b=entry.getValue();
            if (x>=b.x()-3 && y>=b.y()-3 && x<=b.x()+b.width()+3 && y<=b.y()+b.height()+3) found=entry.getKey();
        }
        return found;
    }
    private static int edges(HudRenderer.Bounds b,double x,double y) {
        int result=0;
        if(Math.abs(x-b.x())<=3) result|=LEFT; else if(Math.abs(x-b.x()-b.width())<=3) result|=RIGHT;
        if(Math.abs(y-b.y())<=3) result|=TOP; else if(Math.abs(y-b.y()-b.height())<=3) result|=BOTTOM;
        return result;
    }
    public boolean click(MouseButtonEvent event,boolean musicControls) {
        if(event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !sync()) return false;
        finish();
        String key=widgetAt(event.x(),event.y());
        if(key==null) {
            if(!event.hasShiftDown()) selection.clear();
            // Do not cover the native chat input with a selection gesture.
            if(musicControls && event.y()>Minecraft.getInstance().getWindow().getGuiScaledHeight()-32) return false;
            marquee=new Marquee(event.x(),event.y(),event.x(),event.y(),Set.copyOf(selection));
            return true;
        }
        var b=HudRenderer.bounds().get(key);
        int edge=edges(b,event.x(),event.y());
        if(event.hasShiftDown()) {
            if(!selection.remove(key)) selection.add(key);
            return true;
        }
        // Keep both sides as grab areas while editing; a blank Island click must not open lyrics.
        double musicSide = Math.min(b.width() * .28, Math.max(14, b.height() * .65));
        boolean musicCenter = event.x() >= b.x() + musicSide && event.x() < b.x() + b.width() - musicSide;
        if(edge==0 && musicControls && "music".equals(key) && musicCenter
                && HudRenderer.clickMusic(event.x(),event.y(),event.button())) return true;
        if(!selection.contains(key)) { selection.clear(); selection.add(key); }
        if(locked(key)) return true;
        // A resize affects the touched widget; movement affects the unlocked selection as a group.
        var boxes=new LinkedHashMap<String,HudRenderer.Bounds>();
        if(edge!=0) boxes.put(key,b);
        else for(var selected:selection) if(!locked(selected) && HudRenderer.bounds().containsKey(selected)) boxes.put(selected,HudRenderer.bounds().get(selected));
        if(boxes.isEmpty()) return true;
        materialize(boxes.keySet());
        var targets=new LinkedHashMap<String,ClientConfig.HudPosition>();
        for(var target:boxes.keySet())targets.put(target,widget(target).position());
        drag=new Drag(key,Map.copyOf(boxes),union(boxes.values()),snapshot(boxes.keySet()),Map.copyOf(targets),event.x(),event.y(),edge);
        return true;
    }
    public boolean drag(MouseButtonEvent event,int screenWidth,int screenHeight) {
        if(!active() || event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
        if(!sync()) return true;
        if(marquee!=null) {
            marquee=new Marquee(marquee.x,marquee.y,event.x(),event.y(),marquee.before);
            selection.clear(); selection.addAll(marquee.before);
            double x=Math.min(marquee.x,event.x()), y=Math.min(marquee.y,event.y());
            double right=Math.max(marquee.x,event.x()),bottom=Math.max(marquee.y,event.y());
            for(var e:HudRenderer.bounds().entrySet()) { var b=e.getValue();
                if(b.x()<right && b.x()+b.width()>x && b.y()<bottom && b.y()+b.height()>y) selection.add(e.getKey());
            }
            return true;
        }
        if(drag==null) return true;
        if(drag.edges==0) {
            var neighbors=new ArrayList<HudSnap.Box>();
            for(var e:HudRenderer.bounds().entrySet()) if(!drag.boxes.containsKey(e.getKey())) neighbors.add(box(e.getValue()));
            var settings=context.hudEditor;
            var result=HudSnap.move(drag.group,event.x()-drag.x,event.y()-drag.y,neighbors,screenWidth,screenHeight,
                    settings.snapping&&!event.hasAltDown(),settings.gap);
            guides=result.guides();
            for(var e:drag.boxes.entrySet()) { var b=e.getValue();
                anchor(e.getKey(),b.x()+result.dx(),b.y()+result.dy(),b.width(),b.height(),screenWidth,screenHeight);
            }
        } else {
            var b=drag.boxes.get(drag.key); var initial=drag.before.get(drag.key);
            var result=HudResize.resize(b.x(),b.y(),b.width(),b.height(),initial.scale,drag.edges,
                    event.x()-drag.x,event.y()-drag.y,screenWidth,screenHeight);
            widget(drag.key).position().scale=result.scale();
            anchor(drag.key,result.x(),result.y(),result.width(),result.height(),screenWidth,screenHeight);
        }
        return true;
    }
    public boolean release(MouseButtonEvent event) {
        if(!active() || event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
        finish(); return true;
    }
    public void finish() {
        if(drag!=null) {
            if(contextMatches()) { commit(drag.before); }
            else rollbackDrag();
        }
        drag=null; marquee=null; guides=List.of();
    }
    private void cancel() {
        rollbackDrag();
        drag=null; marquee=null; guides=List.of();
    }
    private void rollbackDrag() {
        if(drag!=null)for(var e:drag.before.entrySet()){var p=drag.targets.get(e.getKey());var before=e.getValue();p.x=before.x;p.y=before.y;p.scale=before.scale;
            restoreAnchor(e.getKey(),before.anchor,context,combat);}
    }
    public boolean scroll(double x,double y,double amount) {
        if(active() || amount==0 || !sync()) return false;
        String key=widgetAt(x,y); if(key==null) return false;
        if(!selection.contains(key)) { selection.clear(); selection.add(key); }
        if(locked(key)) return true;
        materialize(Set.of(key));
        var before=snapshot(Set.of(key)); var p=widget(key).position();
        p.scale=Math.clamp(p.scale+amount*.05*ClientConfig.DEFAULT_HUD_SCALE,ClientConfig.MIN_HUD_SCALE,ClientConfig.MAX_HUD_SCALE);
        commit(before); return true;
    }
    public void toggleLock() {
        if(!sync() || selection.isEmpty()) return;
        finish(); var before=snapshot(selection); boolean lock=!allSelectedLocked();
        if(lock) context.hudEditor.locks(combat).addAll(selection); else context.hudEditor.locks(combat).removeAll(selection);
        commit(before);
    }
    public void toggleSnapping() { var s=BloodHelperClient.config().hudEditor;s.snapping=!s.snapping;BloodHelperClient.saveConfig(); }
    public void toggleGuides() { var s=BloodHelperClient.config().hudEditor;s.guides=!s.guides;BloodHelperClient.saveConfig(); }
    public void toggleAdaptive() { finish(); var s=BloodHelperClient.config().hudEditor; s.adaptive=!s.adaptive; s.edgeAnchors.clear(); BloodHelperClient.saveConfig(); }
    public void cycleGap() { var s=BloodHelperClient.config().hudEditor;s.gap=s.gap>=16?0:s.gap+4;BloodHelperClient.saveConfig(); }
    public void undo() { if(!sync())return;finish();var state=history.undo();if(state!=null){restore(state,context,combat);BloodHelperClient.saveConfig();} }
    public void redo() { if(!sync())return;finish();var state=history.redo();if(state!=null){restore(state,context,combat);BloodHelperClient.saveConfig();} }
    public boolean disableSelected() {
        if (!sync() || selection.isEmpty()) return false;
        finish();
        var keys = new LinkedHashSet<>(selection); keys.removeIf(this::locked);
        if (keys.isEmpty()) return true;
        var before = snapshot(keys);
        for (var key : keys) HudWidgets.setEnabled(key, context, false);
        commit(before); selection.clear();
        return true;
    }
    public boolean keyPressed(KeyEvent event,boolean chat) {
        if(!sync()) return false;
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_DELETE && !event.hasControlDown() && !selection.isEmpty()) return disableSelected();
        boolean control=event.hasControlDown();
        if(control && event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_Z) { if(event.hasShiftDown())redo();else undo();return true; }
        if(control && event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_Y) { redo();return true; }
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_L && (!chat||control)) { toggleLock();return true; }
        if(chat) return false; // Ordinary typing and native chat selection remain available.
        if(control && event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_A) { finish();selection.clear();selection.addAll(HudRenderer.bounds().keySet());return true; }
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_R) { resetPositions();return true; }
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_LEFT || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_UP || event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_DOWN) {
            int step=event.hasShiftDown()?10:1;
            nudge(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_LEFT?-step:event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT?step:0,
                    event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_UP?-step:event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_DOWN?step:0);return true;
        }
        return false;
    }
    private void nudge(int dx,int dy) {
        finish();var boxes=new LinkedHashMap<String,HudRenderer.Bounds>();
        for(var key:selection) if(!locked(key)) boxes.put(key,HudRenderer.bounds().get(key));
        if(boxes.isEmpty())return;
        materialize(boxes.keySet());
        var before=snapshot(boxes.keySet());
        var result=HudSnap.move(union(boxes.values()),dx,dy,List.of(),contextWidth,contextHeight,false,0);
        for(var e:boxes.entrySet()){var b=e.getValue();anchor(e.getKey(),b.x()+result.dx(),b.y()+result.dy(),b.width(),b.height(),contextWidth,contextHeight);}
        commit(before);
    }
    public void resetPositions() {
        if(!sync())return;finish();
        var keys=new LinkedHashSet<>(selection.isEmpty()?HudRenderer.bounds().keySet():selection);keys.removeIf(this::locked);
        if(keys.isEmpty())return;
        var before=snapshot(keys);var defaults=new ClientConfig();
        defaults.armor.layout=context.armor.layout;defaults.itemCounter.layout=context.itemCounter.layout;
        defaults.itemCounter.items=new ArrayList<>(context.itemCounter.items);
        for(var key:keys) {
            context.hudEditor.edgeAnchors.remove(ru.bloodhelper.client.hud.AdaptiveHudLayout.key(key,combat));
            var normal=HudWidgets.get(key,defaults);var p=normal.position();String alignment=normal.alignment();boolean bottom=normal.bottom();
            if(combat){var pose=CombatHudSettings.initialPose(key,p,alignment,bottom);p=pose.position;alignment=pose.alignment;bottom=pose.bottom;}
            apply(key,new Pose(p.x,p.y,p.scale,alignment,bottom,false,HudWidgets.activation(key,context),null),context,combat);
        }
        commit(before);
    }
    /** Keep visible positions; commit their clamped rectangles so unreachable saved offsets recover. */
    public void recoverPositions() {
        if (!sync()) return;
        finish();
        var keys = new LinkedHashSet<>(selection.isEmpty() ? HudRenderer.bounds().keySet() : selection);
        keys.removeIf(this::locked);
        var before = snapshot(keys);
        for (String key : keys) {
            var b = HudRenderer.bounds().get(key);
            if (b == null) continue;
            anchor(key, Math.clamp(b.x(),0,Math.max(0,contextWidth-b.width())),
                    Math.clamp(b.y(),0,Math.max(0,contextHeight-b.height())), b.width(), b.height(), contextWidth, contextHeight);
            context.hudEditor.edgeAnchors.remove(ru.bloodhelper.client.hud.AdaptiveHudLayout.key(key,combat));
        }
        commit(before);
        BloodHelperClient.saveConfig();
    }
    private void materialize(Set<String> keys) {
        if (!context.hudEditor.adaptive) return;
        for (String key : keys) {
            var b = HudRenderer.bounds().get(key);
            if (b != null) {
                anchor(key,b.x(),b.y(),b.width(),b.height(),contextWidth,contextHeight);
                var w=widget(key); var p=w.position();
                context.hudEditor.edgeAnchors.remove(ru.bloodhelper.client.hud.AdaptiveHudLayout.key(key,combat));
                ru.bloodhelper.client.hud.AdaptiveHudLayout.place(context.hudEditor,key,combat,p,w.alignment(),w.bottom(),
                        new ru.bloodhelper.client.hud.HudLayout.Placement(b.x(),b.y(),b.width(),b.height(),p.scale),contextWidth,contextHeight);
            }
        }
    }
    private void commit(Map<String,Pose> before) { var after=snapshot(before.keySet());if(!before.equals(after)){history.record(before,after);BloodHelperClient.saveConfig();} }
    private HudWidgets.Widget widget(String key) { return widget(key,context,combat); }
    private static HudWidgets.Widget widget(String key,ClientConfig c,boolean combat) {
        var normal=HudWidgets.get(key,c);
        if(!combat)return normal;
        var pose=c.combatHud.ensure(key,normal.position(),normal.alignment(),normal.bottom());
        return new HudWidgets.Widget(key,normal.title(),pose.position,pose.alignment,pose.bottom);
    }
    private Map<String,Pose> snapshot(Set<String> keys) {
        var result=new LinkedHashMap<String,Pose>();
        for(var key:keys){var w=widget(key);var p=w.position();
            var a=context.hudEditor.edgeAnchors.get(ru.bloodhelper.client.hud.AdaptiveHudLayout.key(key,combat));
            result.put(key,new Pose(p.x,p.y,p.scale,w.alignment(),w.bottom(),context.hudEditor.locks(combat).contains(key),HudWidgets.activation(key,context),a==null?null:a.copy()));}
        return Map.copyOf(result);
    }
    private static void restore(Map<String,Pose> values,ClientConfig c,boolean combat) {
        var available=new LinkedHashSet<String>();for(var w:HudWidgets.all(c))available.add(w.key());
        for(var e:values.entrySet())if(available.contains(e.getKey()))apply(e.getKey(),e.getValue(),c,combat);
    }
    private static void apply(String key,Pose value,ClientConfig c,boolean combat) {
        HudWidgets.restoreActivation(key,c,value.activation);
        var w=widget(key,c,combat);var p=w.position();p.x=value.x;p.y=value.y;p.scale=value.scale;
        restoreAnchor(key,value.anchor,c,combat);
        if(combat){var pose=c.combatHud.layout.get(key);pose.alignment=value.alignment;pose.bottom=value.bottom;}
        else if(key.equals("cooldowns")){c.cooldowns.alignment=value.alignment;c.cooldowns.bottom=value.bottom;}
        else if(key.equals("pvp")){c.pvp.alignment=value.alignment;c.pvp.bottom=value.bottom;}
        else {ClientConfig.WidgetSettings settings=switch(key){case "armor"->c.armor;case "itemCounter"->c.itemCounter;case "notifications"->c.notifications;case "effects"->c.effects;case "watermark"->c.watermark;case "performance"->c.performance;case "session"->c.session;case "spectatorTimer"->c.spectatorTimer;case "staffStats"->c.staffStats;case "waypoints"->c.waypoints;default->null;};
            if(settings!=null){settings.alignment=value.alignment;settings.bottom=value.bottom;}}
        if(value.locked)c.hudEditor.locks(combat).add(key);else c.hudEditor.locks(combat).remove(key);
    }
    private static void restoreAnchor(String key,ru.bloodhelper.client.config.HudEdgeAnchor anchor,ClientConfig c,boolean combat) {
        String id=ru.bloodhelper.client.hud.AdaptiveHudLayout.key(key,combat);
        if(anchor==null)c.hudEditor.edgeAnchors.remove(id);else c.hudEditor.edgeAnchors.put(id,anchor.copy());
    }
    private void anchor(String key,double x,double y,double w,double h,int sw,int sh) {
        var widget=widget(key);var p=widget.position();
        // Group translation is clamped once before this conversion, preserving member spacing.
        p.x=(x+("CENTER".equals(widget.alignment())?w/2:"RIGHT".equals(widget.alignment())?w:0))/Math.max(1,sw);
        p.y=widget.bottom()?1-(y+h)/Math.max(1,sh):y/Math.max(1,sh);
    }
    private boolean contextMatches() {
        var c=BloodHelperClient.config();var window=Minecraft.getInstance().getWindow();
        return context==c && combatSettings==c.combatHud && editorSettings==c.hudEditor && combat==CombatHudModule.combatLayout(c)
                && java.util.Objects.equals(contextArmorLayout,c.armor.layout) && java.util.Objects.equals(contextItemLayout,c.itemCounter.layout)
                && contextItems.equals(c.itemCounter.items) && contextWidth==window.getGuiScaledWidth() && contextHeight==window.getGuiScaledHeight();
    }
    private boolean sync() {
        var c=BloodHelperClient.config();boolean activeCombat=CombatHudModule.combatLayout(c);
        boolean matches=contextMatches();
        if(!matches){cancel();selection.clear();history.clear();context=c;combatSettings=c.combatHud;editorSettings=c.hudEditor;combat=activeCombat;
            contextArmorLayout=c.armor.layout;contextItemLayout=c.itemCounter.layout;contextItems=List.copyOf(c.itemCounter.items);
            var window=Minecraft.getInstance().getWindow();contextWidth=window.getGuiScaledWidth();contextHeight=window.getGuiScaledHeight();}
        if (drag != null && !HudRenderer.bounds().keySet().containsAll(drag.boxes.keySet())) cancel();
        selection.removeIf(key -> !HudRenderer.bounds().containsKey(key) || !HudWidgets.enabled(key,c));
        return HudRenderer.renderedCombatLayout()==activeCombat;
    }
    private static HudSnap.Box box(HudRenderer.Bounds b) { return new HudSnap.Box(b.x(),b.y(),b.width(),b.height()); }
    private static HudSnap.Box union(Iterable<HudRenderer.Bounds> boxes) {
        double x=Double.MAX_VALUE,y=x,right=-x,bottom=-x;
        for(var b:boxes){x=Math.min(x,b.x());y=Math.min(y,b.y());right=Math.max(right,b.x()+b.width());bottom=Math.max(bottom,b.y()+b.height());}
        return new HudSnap.Box(x,y,right-x,bottom-y);
    }
    public void render(GuiGraphicsExtractor g,int mouseX,int mouseY,boolean chat) {
       
        if(!sync())return;
        String hot=widgetAt(mouseX,mouseY);int accent=ThemeColors.icon(BloodHelperClient.config().accent);
        if(context.hudEditor.guides)for(var guide:guides){
            int p=(int)Math.round(guide.coordinate()),from=(int)Math.round(guide.from()),to=(int)Math.round(guide.to());int color=UiDraw.alpha(accent,150);
            if(guide.vertical())g.fill(p,from,p+1,to,color);else g.fill(from,p,to,p+1,color);
            if(guide.gap()>=0){String label=Math.round(guide.gap())+" px";CustomFont.medium().draw(g,label,guide.vertical()?p+4:from+4,guide.vertical()?from+2:p+3,7,accent);}
        }
        for(var entry:HudRenderer.bounds().entrySet()) {
            boolean selected=selection.contains(entry.getKey()),hovered=entry.getKey().equals(hot),locked=locked(entry.getKey());
            if(chat&&!selected&&!hovered)continue;
            var b=entry.getValue();int color=selected?UiDraw.alpha(accent,220):hovered?0xCFCDD0DA:0x666C7280;
            if(selected||hovered)g.outline(b.x()-1,b.y()-1,b.width()+2,b.height()+2,color);
            if(locked){drawLock(g,b.x()+b.width()-10,b.y()+2,color);continue;}
            for(int dx:new int[]{0,b.width()})for(int dy:new int[]{0,b.height()}){
                if(selected||hovered)UiDraw.rounded(g,b.x()+dx-2,b.y()+dy-2,4,4,1,color);
                else {g.fill(b.x()+dx-2,b.y()+dy,b.x()+dx+3,b.y()+dy+1,color);g.fill(b.x()+dx,b.y()+dy-2,b.x()+dx+1,b.y()+dy+3,color);}
            }
        }
        if(marquee!=null){int x=(int)Math.min(marquee.x,marquee.endX),y=(int)Math.min(marquee.y,marquee.endY),w=(int)Math.abs(marquee.endX-marquee.x),h=(int)Math.abs(marquee.endY-marquee.y);
            g.fill(x,y,x+w,y+h,UiDraw.alpha(accent,22));g.outline(x,y,w,h,UiDraw.alpha(accent,180));}
    }

    private static void drawLock(GuiGraphicsExtractor g,int x,int y,int color) { UiDraw.outline(g,x+2,y,5,7,2,color);UiDraw.rounded(g,x,y+5,9,6,2,color); }
}
