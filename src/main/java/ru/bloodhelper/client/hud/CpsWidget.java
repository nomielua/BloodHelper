package ru.bloodhelper.client.hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.modules.PlayerMetrics;
public final class CpsWidget {
 private CpsWidget() {}
 public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
  var s=c.cps; if(!s.enabled&&!preview)return; long now=System.nanoTime(); StringBuilder v=new StringBuilder();
  if(s.left||preview)v.append("LMB ").append(preview?7:PlayerMetrics.LEFT.count(now));
  if(s.right||preview){if(!v.isEmpty())v.append("  ");v.append("RMB ").append(preview?3:PlayerMetrics.RIGHT.count(now));}
  if(s.middle||preview){if(!v.isEmpty())v.append("  ");v.append("MMB ").append(preview?1:PlayerMetrics.MIDDLE.count(now));}
  if(v.isEmpty())return; boolean simple="SIMPLE".equals(s.style); int width=HudStyle.width(v.toString())+8;
  HudRenderer.begin(g,"cps",s.position,s.alignment,s.bottom,width,simple?15:24); try { if(!simple&&c.background&&c.backgroundAlpha>0)HudStyle.surface(g,0,0,width,24,7,c); HudStyle.text(g,v.toString(),4,simple?3:6,HudStyle.TEXT,s.shadow); } finally {g.pose().popMatrix();}
 }
}
