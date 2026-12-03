package ru.bloodhelper.client.gui;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.hud.HudRenderer;
import ru.bloodhelper.client.hud.HudStyle;

/** Compact shared actions; no independent widget tree or per-frame text measurement cache. */
final class HudEditorControls {
    private final HudInteraction interaction;
    private final Map<String,HudRenderer.Bounds> buttons=new LinkedHashMap<>();
    HudEditorControls(HudInteraction interaction){this.interaction=interaction;}
    void clear(){buttons.clear();}
    void render(GuiGraphicsExtractor g,int x,int y,int width,int mouseX,int mouseY){
        buttons.clear();var settings=BloodHelperClient.config().hudEditor;
        String[] keys={"undo","redo","lock","snap","guides","gap"};
        String[] labels={HudStyle.tr("Отмена","Undo"),HudStyle.tr("Повтор","Redo"),
                interaction.allSelectedLocked()?HudStyle.tr("Разблок.","Unlock"):HudStyle.tr("Замок","Lock"),
                HudStyle.tr("Магнит","Snap"),HudStyle.tr("Линии","Guides"),settings.gap+" px"};
        var font=CustomFont.medium();int accent=ThemeColors.icon(BloodHelperClient.config().accent);
        for(int i=0;i<keys.length;i++){
            int left=x+i*width/keys.length,right=x+(i+1)*width/keys.length-3;
            var box=new HudRenderer.Bounds(left,y,Math.max(1,right-left),20);buttons.put(keys[i],box);
            boolean enabled=switch(keys[i]){case "undo"->interaction.canUndo();case "redo"->interaction.canRedo();case "lock"->interaction.selectedCount()>0;default->true;};
            boolean selected=switch(keys[i]){case "lock"->interaction.allSelectedLocked();case "snap"->settings.snapping;case "guides"->settings.guides;default->false;};
            boolean hovered=box.contains(mouseX,mouseY)&&enabled;
            int surface=selected?UiDraw.blend(0xFF242830,accent,.17):hovered?0xFF333841:0xFF242830;
            UiDraw.border(g,left,y,box.width(),20,5,ThemeColors.surface(surface),selected?UiDraw.alpha(accent,160):ThemeColors.surface(0xFF454B55));
            String text=font.ellipsize(labels[i],8f,box.width()-6);
            font.draw(g,text,left+(box.width()-font.width(text,8f))/2,y+6,8f,enabled?HudStyle.TEXT:HudStyle.MUTED);
        }
    }
    boolean click(MouseButtonEvent event){
        if(event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return false;
        for(var e:buttons.entrySet())if(e.getValue().contains(event.x(),event.y())){
            switch(e.getKey()){case "undo"->interaction.undo();case "redo"->interaction.redo();case "lock"->interaction.toggleLock();
                case "snap"->interaction.toggleSnapping();case "guides"->interaction.toggleGuides();case "gap"->interaction.cycleGap();default->throw new IllegalStateException();}
            return true;
        }
        return false;
    }
    boolean contains(double x,double y){for(var b:buttons.values())if(b.contains(x,y))return true;return false;}
}
