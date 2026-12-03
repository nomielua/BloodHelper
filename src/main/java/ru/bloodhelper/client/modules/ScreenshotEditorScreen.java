package ru.bloodhelper.client.modules;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Supplier;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import ru.bloodhelper.client.gui.BackgroundMenuScreen;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.CustomFont;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Opens only from a locally generated chat action. Editing and encoding run off the render thread. */
public final class ScreenshotEditorScreen extends Screen implements BackgroundMenuScreen {
    private final Screen parent;
    private final Path original;
    private final Identifier texture=Identifier.fromNamespaceAndPath("bloodhelper","screenshot_editor/"+UUID.randomUUID());
    private ScreenshotImages.Tool tool;
    private BufferedImage image, undo;
    private boolean busy, ready, dragging;
    private int generation, ix,iy,iw,ih,tw,th,startX,startY,endX,endY;
    private String status="";
    public ScreenshotEditorScreen(Screen parent,Path file,ScreenshotImages.Tool tool) {
        super(Component.literal(tr("Редактор скриншота","Screenshot editor")));this.parent=parent;this.original=file;this.tool=tool;
    }
    @Override protected void init() {
        String[] labels={tr("Обрезать","Crop"),tr("Замазать","Redact"),tr("Стрелка","Arrow"),tr("Отменить","Undo"),tr("Сохранить","Save"),tr("Скопировать","Copy"),tr("Назад","Back")};
        int bw=Math.max(32,Math.min(94,(width-24)/7)), x=(width-bw*7)/2;
        for(int i=0;i<labels.length;i++) {
            int action=i;
            addRenderableWidget(new EditorButton(x+i*bw,27,bw-3,20,labels[i],action));
        }
        if(image==null&&!busy)load();
    }
    private void load() {
        busy=true;status=tr("Загрузка…","Loading…");int token=++generation;
        var client=minecraft;
        Util.ioPool().execute(()->{
            try {publish(token,ScreenshotImages.read(ScreenshotActions.allowed(original)),null);}
            catch(Exception failure){client.execute(()->{if(token==generation){busy=false;status=tr("Не удалось открыть изображение","Could not open image");}});}
        });
    }
    private void publish(int token,BufferedImage result,BufferedImage previous)throws Exception {
        double scale=Math.min(1,Math.min(1600.0/result.getWidth(),1000.0/result.getHeight()));
        var preview=new BufferedImage(Math.max(1,(int)(result.getWidth()*scale)),Math.max(1,(int)(result.getHeight()*scale)),BufferedImage.TYPE_INT_ARGB);
        var graphics=preview.createGraphics();
        try {graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);graphics.drawImage(result,0,0,preview.getWidth(),preview.getHeight(),null);}
        finally {graphics.dispose();}
        NativeImage pixels=NativeImage.read(new ByteArrayInputStream(ScreenshotImages.png(preview)));
        minecraft.execute(()->{
            if(token!=generation){pixels.close();return;}
            try {
                tw=pixels.getWidth();th=pixels.getHeight();
                minecraft.getTextureManager().register(texture,new DynamicTexture(()->"BloodHelper screenshot editor",pixels));
                image=result;undo=previous;ready=true;busy=false;status="";
            } catch(RuntimeException failure){pixels.close();busy=false;status=tr("Не удалось показать изображение","Could not display image");}
        });
    }
    private void action(int action) {
        if(action==6){onClose();return;}
        if(busy)return;
        if(action<3){tool=ScreenshotImages.Tool.values()[action];return;}
        if(image==null)return;
        if(action==3) {
            if(undo!=null){var previous=undo;update(()->previous,false);}return;
        }
        var snapshot=image;busy=true;status=action==4?tr("Сохраняю…","Saving…"):tr("Копирую…","Copying…");
        int token=generation;
        Util.ioPool().execute(()->{
            String message;
            try {
                if(action==4){Path file=ScreenshotImages.saveCopy(ScreenshotActions.allowed(original),snapshot);ScreenshotActions.saved(file);message=tr("Сохранена отдельная копия","Saved a separate copy");}
                else {ImageClipboard.copy(snapshot);message=tr("Изображение скопировано в буфер обмена","Image copied to clipboard");}
            } catch(Exception failure){message=tr("Операция не удалась","Operation failed");}
            String result=message;
            minecraft.execute(()->{if(token==generation){busy=false;status=result;}});
        });
    }
    private void update(Supplier<BufferedImage> operation,boolean retainUndo) {
        busy=true;int token=++generation;
        // At most one undo image; avoid doubling memory for large screenshots.
        BufferedImage previous=retainUndo&&(long)image.getWidth()*image.getHeight()<=8_388_608?image:null;
        Util.ioPool().execute(()->{
            try{publish(token,operation.get(),previous);}
            catch(Exception failure){minecraft.execute(()->{if(token==generation){busy=false;status=tr("Не удалось изменить изображение","Could not edit image");}});}
        });
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){g.fill(0,0,width,height,0xFF0D0F14);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        centered(g,title.getString(),8,12,0xFFF0F2F6);
        if(ready) {
            float scale=Math.min((width-24f)/tw,Math.max(1,height-99f)/th);
            iw=Math.max(1,(int)(tw*scale));ih=Math.max(1,(int)(th*scale));ix=(width-iw)/2;iy=54+(height-99-ih)/2;
            g.blit(RenderPipelines.GUI_TEXTURED,texture,ix,iy,0,0,iw,ih,tw,th,tw,th);
            if(dragging) {
                int x=screenX(startX), y=screenY(startY), ex=screenX(endX),ey=screenY(endY);
                int l=Math.min(x,ex),t=Math.min(y,ey),r=Math.max(x,ex),b=Math.max(y,ey);
                int color=tool==ScreenshotImages.Tool.REDACT?0xDD14161C:0x448AE0C0;
                g.fill(l,t,r+1,b+1,color);g.outline(l,t,Math.max(1,r-l+1),Math.max(1,b-t+1),0xFF8AE0C0);
            }
        }
        String hint=!status.isEmpty()?status:tool==ScreenshotImages.Tool.CROP?tr("Выдели область для обрезки","Drag to crop"):
                tool==ScreenshotImages.Tool.REDACT?tr("Выдели область: она будет закрашена","Drag to cover an area"):
                tr("Проведи стрелку от начала к концу","Drag from arrow tail to tip");
        centered(g,hint,height-30,10,0xFFE0E4EA);
        if(image!=null)centered(g,image.getWidth()+" × "+image.getHeight(),height-16,9,0xFF9DA5B5);
        super.extractRenderState(g,mx,my,delta);
    }
    private void centered(GuiGraphicsExtractor g,String text,int y,int size,int color) {
        var f=CustomFont.regular();String visible=f.ellipsize(text,size,Math.max(1,width-20));
        f.drawRaw(g,visible,(width-f.width(visible,size))/2,y,size,color);
    }
    private final class EditorButton extends Button {
        private final int actionId;
        EditorButton(int x,int y,int w,int h,String label,int actionId) {
            super(x,y,w,h,Component.literal(label),b->action(actionId),DEFAULT_NARRATION);this.actionId=actionId;
        }
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta) {
            boolean selected=actionId<3&&tool.ordinal()==actionId;
            int fill=selected?0xFF28443F:isHoveredOrFocused()?0xFF303743:0xFF1B2029;
            UiDraw.border(g,getX(),getY(),getWidth(),getHeight(),5,fill,selected?0xFF8AE0C0:0xFF485363);
            var f=CustomFont.medium();String label=f.ellipsize(getMessage().getString(),10,getWidth()-8);
            f.drawRaw(g,label,getX()+(getWidth()-f.width(label,10))/2,getY()+4,10,busy&&actionId!=6?0xFF89919D:0xFFE3E9EF);
        }
    }
    private int pixelX(double x){return Math.clamp((int)((x-ix)*image.getWidth()/iw),0,image.getWidth()-1);}
    private int pixelY(double y){return Math.clamp((int)((y-iy)*image.getHeight()/ih),0,image.getHeight()-1);}
    private int screenX(int x){return ix+(int)((long)x*iw/image.getWidth());}
    private int screenY(int y){return iy+(int)((long)y*ih/image.getHeight());}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubled) {
        if(super.mouseClicked(event,doubled))return true;
        if(!busy&&ready&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&event.x()>=ix&&event.x()<ix+iw&&event.y()>=iy&&event.y()<iy+ih) {
            dragging=true;startX=endX=pixelX(event.x());startY=endY=pixelY(event.y());return true;
        }return false;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if(dragging){endX=pixelX(event.x());endY=pixelY(event.y());return true;}return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if(dragging&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            dragging=false;endX=pixelX(event.x());endY=pixelY(event.y());
            if(Math.abs(endX-startX)+Math.abs(endY-startY)>=3) {
                var source=image;var selected=tool;int x1=startX,y1=startY,x2=endX,y2=endY;
                update(()->ScreenshotImages.edit(source,selected,x1,y1,x2,y2),true);
            }return true;
        }return super.mouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_Z&&event.hasControlDown()){action(3);return true;}
        return super.keyPressed(event);
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void removed(){generation++;dragging=false;if(ready)minecraft.getTextureManager().release(texture);ready=false;image=null;undo=null;}
    @Override public boolean isPauseScreen(){return false;}
}
