package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.hud.NotificationInbox;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class NotificationHistoryScreen extends ModuleDetailScreen {
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
    public NotificationHistoryScreen(Screen parent){super(parent,"Notifications");NotificationInbox.markRead();}
    @Override protected void renderPanel(GuiGraphicsExtractor g,int mx,int my,float delta){
        frame(g,tr("История уведомлений","Notification history"),mx,my);
        button(g,left+14,bodyTop,135,tr("Тишина на 15 мин","Snooze 15 min"),mx,my,()->NotificationInbox.snooze(15));
        button(g,left+157,bodyTop,135,tr("Тишина на час","Snooze 1 hour"),mx,my,()->NotificationInbox.snooze(60));
        button(g,left+300,bodyTop,135,tr("Включить снова","Resume alerts"),mx,my,()->NotificationInbox.snooze(0));
        bodyTop+=30;
        text(g,NotificationInbox.snoozed()?tr("Без звука и плашек до ","Sound and cards paused until ")+TIME.format(Instant.ofEpochMilli(NotificationInbox.snoozedUntil())):tr("Уведомления включены","Notifications enabled"),left+14,bodyTop,MUTED);bodyTop+=24;
        var entries=NotificationInbox.entries();
        int total=0;for(var e:entries)total+=42+CustomFont.regular().wrap(e.body(),11,panelWidth-42).size()*14;
        scrollbar(g,total);int y=bodyTop-scroll;
        g.enableScissor(left+10,bodyTop,left+panelWidth-10,bodyBottom);
        try {
            for(var e:entries){
                var lines=CustomFont.regular().wrap(e.body(),11,panelWidth-42);int height=42+lines.size()*14;
                if(y+height>=bodyTop&&y<bodyBottom){
                    text(g,TIME.format(Instant.ofEpochMilli(e.time()))+" · "+e.source(),left+14,y,MUTED);
                    text(g,CustomFont.regular().ellipsize(e.title(),11,panelWidth-36),left+14,y+16,TEXT);
                    int lineY=y+32;for(String line:lines){text(g,line,left+14,lineY,TEXT);lineY+=14;}
                }
                y+=height;if(y>=bodyBottom)break;
            }
        }finally{g.disableScissor();}
        if(entries.isEmpty())text(g,tr("Пока нет уведомлений","No notifications yet"),left+14,bodyTop+10,MUTED);
        footer(g,tr("Последние 200 уведомлений сохраняются на этом устройстве","Last 200 notifications are stored on this device"));
    }
}
