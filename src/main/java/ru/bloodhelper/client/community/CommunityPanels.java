package ru.bloodhelper.client.community;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.hud.NotificationInbox;
/** A bounded left card. Hover never changes its size or overlaps the central menu. */
public final class CommunityPanels {
 private CommunityPanels(){}
 private static CommunityFeed.Panel cachedPanel;
 private static int cachedWidth,offset;
 private static java.util.List<String> lines=java.util.List.of();
 private static ChangelogLayout.Box box=new ChangelogLayout.Box(10,10,0,0,0);
 private static void prepare(CommunityFeed.Panel panel,int width,int height){
  var available=ChangelogLayout.box(width,height,Integer.MAX_VALUE);
  if(!java.util.Objects.equals(panel,cachedPanel)||cachedWidth!=available.width()){
   cachedPanel=panel;cachedWidth=available.width();offset=0;
   lines=available.width()==0?java.util.List.of():CustomFont.regular().wrap(panel.body().replaceAll("\n[ \t]*\n+","\n"),7.5f,available.width()-20);
  }
  box=ChangelogLayout.box(width,height,lines.size());offset=Math.clamp(offset,0,Math.max(0,lines.size()-box.rows()));
 }
 public static void title(GuiGraphicsExtractor g,int width,int height){
  var panel=CommunityFeed.mainMenu();if(panel==null){box=new ChangelogLayout.Box(10,10,0,0,0);return;}
  prepare(panel,width,height);if(box.width()==0)return;
  LiquidGlass.surfaceMenu(g,box.x(),box.y(),box.width(),box.height(),6,0xE620222B,BloodHelperClient.config());
  CustomFont.medium().draw(g,CustomFont.medium().ellipsize(panel.title(),9,box.width()-18),box.x()+8,box.y()+7,9,0xFFF1F1F3);
  g.enableScissor(box.x()+6,box.y()+25,box.x()+box.width()-6,box.y()+box.height()-6);
  try{for(int row=0;row<box.rows()&&offset+row<lines.size();row++)CustomFont.regular().draw(g,lines.get(offset+row),box.x()+8,box.y()+26+row*10,7.5f,0xFFD2D3DB);}finally{g.disableScissor();}
  if(lines.size()>box.rows()){
   int track=box.height()-32,thumb=Math.max(9,track*box.rows()/lines.size());int y=box.y()+26+(track-thumb)*offset/Math.max(1,lines.size()-box.rows());
   g.fill(box.x()+box.width()-4,y,box.x()+box.width()-3,y+thumb,0x667F8491);
  }
 }
 public static boolean scroll(double x,double y,double amount,int width,int height){
  var panel=CommunityFeed.mainMenu();if(panel==null||!Double.isFinite(amount)||amount==0)return false;
  prepare(panel,width,height);
  if(!box.contains(x,y)||lines.size()<=box.rows())return false;
  offset=Math.clamp(offset+(amount<0?3:-3),0,lines.size()-box.rows());return true;
 }
    /** Draw above the menu; screen geometry reserves this area. No changelog buttons. */
    public static void menu(GuiGraphicsExtractor g,int width){
        if(NotificationInbox.snoozed())return;
        var messages=CommunityFeed.messages();if(messages.isEmpty())return;
        var message=messages.getLast();
        LiquidGlass.surfaceMenu(g,0,-69,width,59,10,0xED20222B,BloodHelperClient.config());
        CustomFont.medium().draw(g,CustomFont.medium().ellipsize(message.title(),12,width-32),16,-59,12,0xFFF1F1F3);
        var lines=CustomFont.regular().wrap(message.body(),11,width-32);
        for(int i=0;i<Math.min(2,lines.size());i++)CustomFont.regular().draw(g,CustomFont.regular().ellipsize(lines.get(i),11,width-32),16,-40+i*13,11,0xFFD2D3DB);
    }
    public static boolean menuVisible(){return !NotificationInbox.snoozed()&&!CommunityFeed.messages().isEmpty();}
}
