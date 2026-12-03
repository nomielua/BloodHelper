package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.config.CrosshairSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Presets, drawing and an interactive preview in the existing BloodHelper window style. */
public final class CrosshairScreen extends ModuleDetailScreen {
    private static final String[] RU={"Крест","Точка","Круг","Круг с точкой","Квадрат","Ромб","Косой крест","T-образный","Скобки","Крест с точкой","Уголок","Звезда","Сердце","Смайлик"};
    private static final String[] EN={"Cross","Dot","Circle","Circle + dot","Square","Diamond","X","T shape","Brackets","Cross + dot","Chevron","Star","Heart","Smile"};
    private static final String[] MODES={"SIMPLE","PRESET","CUSTOM"};
    private final List<CrosshairPattern.Mask> thumbnails=new ArrayList<>();
    private int background,previewTarget,gridX,gridY,cell,gridSide,paintButton=-1,lastX=-1,lastY=-1;
    private boolean dirty;
    private String notice="";
    private long noticeUntil;
    public CrosshairScreen(Screen parent){
        super(parent,"Crosshair");
        for(String name:CrosshairPattern.PRESETS){var c=new CrosshairSettings();c.mode="PRESET";c.preset=name;c.dot=false;c.size=5;c.gap=2;thumbnails.add(CrosshairPattern.create(c));}
    }
    private CrosshairSettings config(){return ConfigStore.get().crosshair;}
    @Override protected int preferredPanelWidth(){return 720;}
    @Override protected int preferredPanelHeight(){return 450;}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        var c=config();frame(g,"Crosshair",mx,my);
        int tab=Math.max(45,(panelWidth-130)/3);
        String[] names={tr("Обычный","Simple"),tr("Готовые","Presets"),tr("Свой рисунок","Custom")};
        for(int i=0;i<3;i++){int index=i;int x=left+14+i*(tab+4);
            button(g,x,bodyTop,tab,names[i],mx,my,()->{finishPaint();c.mode=MODES[index];save();});
            if(c.mode.equals(MODES[i]))UiDraw.outline(g,x,bodyTop,tab,21,6,ThemeColors.accent());}
        button(g,left+panelWidth-94,bodyTop,80,c.enabled?tr("Включён","Enabled"):tr("Выключен","Disabled"),mx,my,()->{c.enabled=!c.enabled;save();});
        bodyTop+=29;scrollbar(g,330);
        int x=left+14,y=bodyTop-scroll,lw=(panelWidth-44)*53/100,rx=x+lw+16,rw=panelWidth-42-lw;
        gridSide=0;
        g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        try {
            if(c.mode.equals("CUSTOM")){
                text(g,CustomFont.regular().ellipsize(tr("ЛКМ — рисовать · ПКМ — стирать","Left: draw · Right: erase"),11,lw),x,y+2,MUTED);
                cell=Math.max(2,Math.min(8,(lw-6)/c.gridSize));gridSide=cell*c.gridSize;gridX=x+(lw-gridSide)/2;gridY=y+22;
                g.fill(gridX-1,gridY-1,gridX+gridSide+1,gridY+gridSide+1,0xFF60606C);
                for(int yy=0;yy<c.gridSize;yy++)for(int xx=0;xx<c.gridSize;xx++){
                    int color=(c.pixels[yy]&(1<<xx))!=0?c.color:((xx+yy)%2==0?0xFF202026:0xFF303038);
                    g.fill(gridX+xx*cell,gridY+yy*cell,gridX+(xx+1)*cell-1,gridY+(yy+1)*cell-1,color);
                }
                int gy=gridY+gridSide+9;
                control(g,x,gy,lw/2-3,tr("Очистить","Clear"),mx,my,()->{java.util.Arrays.fill(c.pixels,0);save();});
                control(g,x+lw/2+3,gy,lw/2-3,c.gridSize+" × "+c.gridSize,mx,my,()->{CrosshairPattern.resize(c,c.gridSize==31?17:c.gridSize==17?25:31);save();});
            }else if(c.mode.equals("PRESET")){
                int w=(lw-6)/2;
                for(int i=0;i<thumbnails.size();i++){
                    int index=i,px=x+(i%2)*(w+6),py=y+(i/2)*39;
                    UiDraw.rounded(g,px,py,w,36,5,ThemeColors.surface(0xFF303039));
                    text(g,CustomFont.regular().ellipsize(tr(RU[i],EN[i]),10,w-10),px+5,py+3,TEXT);
                    if(py>=bodyTop&&py+36<=bodyBottom)actions.add(new Action(px,py,w,36,()->{c.preset=CrosshairPattern.PRESETS.get(index);c.dot=false;save();}));
                    CrosshairRenderer.paint(g,thumbnails.get(i),px+w/2,py+29,.65,0xFFEFEFF4,false);
                    if(c.preset.equals(CrosshairPattern.PRESETS.get(i)))UiDraw.outline(g,px,py,w,36,5,ThemeColors.accent());
                }
            }else{
                number(g,x,y,lw,tr("Длина линий","Line length"),c.size,1,12,v->c.size=v,mx,my);
                number(g,x,y+36,lw,tr("Толщина","Thickness"),c.thickness,1,6,v->c.thickness=v,mx,my);
                number(g,x,y+72,lw,tr("Зазор","Gap"),c.gap,0,10,v->c.gap=v,mx,my);
                control(g,x,y+111,lw,tr("Точка в центре: ","Center dot: ")+(c.dot?tr("да","on"):tr("нет","off")),mx,my,()->{c.dot=!c.dot;save();});
                number(g,x,y+144,lw,tr("Размер точки","Dot size"),c.dotSize,1,6,v->c.dotSize=v,mx,my);
                number(g,x,y+180,lw,tr("Обводка","Outline"),c.outline,0,3,v->c.outline=v,mx,my);
                control(g,x,y+222,lw,tr("Редактировать по пикселям","Edit as pixels"),mx,my,()->{CrosshairPattern.editCurrent(c);save();});
                text(g,CustomFont.regular().ellipsize(tr("Цвета и масштаб — в настройках модуля.","Colors and scale are in module settings."),11,lw),x,y+256,MUTED);
            }
            int ph=146;previewBackground(g,rx,y,rw,ph);
            boolean inside=mx>=rx&&mx<rx+rw&&my>=Math.max(y,bodyTop)&&my<Math.min(y+ph,bodyBottom);
            int cx=inside?Math.clamp(mx,rx+10,rx+rw-10):rx+rw/2,cy=inside?Math.clamp(my,y+10,y+ph-10):y+ph/2;
            if (y+ph>bodyTop && y<bodyBottom) {
                g.enableScissor(rx,Math.max(bodyTop,y),rx+rw,Math.min(bodyBottom,y+ph));
                CrosshairRenderer.draw(g,cx,cy,c,previewTarget,true);g.disableScissor();
            }
            for(int i=0;i<4;i++){int value=i,bw=(rw-12)/4;control(g,rx+i*(bw+4),y+153,bw,Integer.toString(i+1),mx,my,()->background=value);}
            control(g,rx,y+182,rw,tr("Цель: ","Target: ")+(previewTarget==1?tr("враг","enemy"):previewTarget==2?tr("союзник","friendly"):tr("нет","none")),mx,my,()->previewTarget=(previewTarget+1)%3);
            control(g,rx,y+211,rw,tr("Скопировать код формы","Copy shape code"),mx,my,()->{
                try{minecraft.keyboardHandler.setClipboard(CrosshairPattern.encode(c));message(tr("Код BHCH-1 скопирован","BHCH-1 code copied"));}
                catch(IllegalArgumentException e){message(tr("Для кода уменьши прицел до 31 × 31","Reduce the drawing to 31 x 31 to share"));}});
            control(g,rx,y+240,rw,tr("Вставить код формы","Paste shape code"),mx,my,()->{
                try{CrosshairPattern.decode(minecraft.keyboardHandler.getClipboard(),c);save();message(tr("Прицел загружен","Crosshair imported"));}
                catch(IllegalArgumentException e){message(tr("Нужен корректный код BloodHelper BHCH-1","A valid BloodHelper BHCH-1 code is required"));}});
            if(!c.mode.equals("CUSTOM"))control(g,rx,y+269,rw,tr("Из этой формы — свой рисунок","Make this shape editable"),mx,my,()->{CrosshairPattern.editCurrent(c);save();});
        }finally{g.disableScissor();}
        footer(g,System.nanoTime()<noticeUntil?notice:tr("Автосохранение · Delete — очистить рисунок · цвета и масштаб в настройках модуля","Autosaved · Delete clears drawing · colors and scale in module settings"));
    }
    private void previewBackground(GuiGraphicsExtractor g,int x,int y,int w,int h){
        int[] sky={0xFF84B9E2,0xFFB4BABF,0xFF3D1519,0xFF111B35},ground={0xFF477139,0xFF555B61,0xFF6F2429,0xFF202A26};
        g.fill(x,y,x+w,y+h,sky[background]);g.fill(x,y+h/2,x+w,y+h,ground[background]);
        for(int yy=y+h/2;yy<y+h;yy+=14)for(int xx=x;xx<x+w;xx+=18)
            if(((xx-x)/18+(yy-y)/14)%2==0)g.fill(xx,yy,Math.min(xx+17,x+w),Math.min(yy+13,y+h),UiDraw.alpha(0xFFFFFF,18));
    }
    private void control(GuiGraphicsExtractor g,int x,int y,int w,String label,int mx,int my,Runnable action){
        if(y<bodyTop||y+21>bodyBottom)return;
        button(g,x,y,w,label,mx,my,action);
    }
    private void number(GuiGraphicsExtractor g,int x,int y,int w,String label,int value,int min,int max,java.util.function.IntConsumer setter,int mx,int my){
        text(g,CustomFont.regular().ellipsize(label+": "+value,11,Math.max(1,w-65)),x,y+7,TEXT);
        control(g,x+w-58,y,26,"−",mx,my,()->{setter.accept(Math.max(min,value-1));save();});
        control(g,x+w-28,y,26,"+",mx,my,()->{setter.accept(Math.min(max,value+1));save();});
    }
    private boolean paint(double mx,double my){
        var c=config();
        if(!c.mode.equals("CUSTOM")||gridSide<=0||mx<gridX||mx>=gridX+gridSide||my<gridY||my>=gridY+gridSide||my<bodyTop||my>=bodyBottom){lastX=lastY=-1;return false;}
        int x=(int)(mx-gridX)/cell,y=(int)(my-gridY)/cell;
        int fromX=lastX<0?x:lastX,fromY=lastY<0?y:lastY,steps=Math.max(Math.abs(x-fromX),Math.abs(y-fromY));
        for(int i=0;i<=steps;i++){
            int px=steps==0?x:fromX+(int)Math.round((x-fromX)*i/(double)steps),py=steps==0?y:fromY+(int)Math.round((y-fromY)*i/(double)steps);
            int before=c.pixels[py];c.pixels[py]=paintButton==0?before|(1<<px):before&~(1<<px);dirty|=before!=c.pixels[py];
        }
        lastX=x;lastY=y;return true;
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e,boolean doubled){
        if(e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT||e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT){paintButton=e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT?0:1;if(paint(e.x(),e.y()))return true;paintButton=-1;}
        return super.panelMouseClicked(e,doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e,double dx,double dy){
        if(paintButton>=0){paint(e.x(),e.y());return true;}return super.panelMouseDragged(e,dx,dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e){if(paintButton>=0){finishPaint();return true;}return super.panelMouseReleased(e);}
    @Override public boolean keyPressed(KeyEvent e){
        if(e.key()==InputConstants.KEYCODE_DELETE&&config().mode.equals("CUSTOM")){finishPaint();java.util.Arrays.fill(config().pixels,0);save();return true;}
        return super.keyPressed(e);
    }
    @Override public void removed(){finishPaint();super.removed();}
    @Override public void onClose(){finishPaint();super.onClose();}
    private void finishPaint(){paintButton=-1;lastX=lastY=-1;if(dirty){dirty=false;save();}}
    private void save(){BloodHelperClient.saveConfig();}
    private void message(String text){notice=text;noticeUntil=System.nanoTime()+4_000_000_000L;}
}
