package ru.bloodhelper.client.hud;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.WaypointSettings;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.StreamerMode;
import ru.bloodhelper.client.modules.WaypointMath;
import ru.bloodhelper.client.modules.WaypointsModule;

/** A compact compass list with per-waypoint bearing, rather than a map or entity tracker. */
public final class WaypointsWidget {
    private WaypointsWidget() {}
    public record Hit(String id,String scope,HudRenderer.Bounds bounds) {}
    private static final java.util.ArrayList<Hit> hits=new java.util.ArrayList<>();
    private static long drawnAt; private static Object connection; private static int screenWidth,screenHeight;
    public static List<Hit> hitRows() {return List.copyOf(hits);}
    public static boolean click(double x,double y,int button) {
        var mc=Minecraft.getInstance();var c=ru.bloodhelper.client.BloodHelperClient.config();
        if(button!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)
                || ru.bloodhelper.client.BloodHelperClient.isChatHudEditing() || !c.waypoints.enabled || !c.waypoints.showList
                || HudRenderer.bounds().get("waypoints")==null || StreamerMode.hideCoordinates() || mc.getConnection()!=connection || System.nanoTime()-drawnAt>500_000_000L
                || mc.getWindow().getGuiScaledWidth()!=screenWidth || mc.getWindow().getGuiScaledHeight()!=screenHeight) return false;
        for(var hit:List.copyOf(hits)) if(hit.bounds.contains(x,y))return WaypointsModule.editSaved(hit.id,hit.scope,mc.gui.screen());
        return false;
    }
    private static final List<WaypointSettings.Entry> EXAMPLES = List.of(example());
    private static WaypointSettings.Entry example() {
        var entry = new WaypointSettings.Entry(); entry.name = "Waypoint"; entry.x = 128; entry.y = 64; entry.z = -256; return entry;
    }

    public static void render(GuiGraphicsExtractor g, ClientConfig config, boolean preview) {
        hits.clear();drawnAt=0;
        if (StreamerMode.hideCoordinates() || (!preview && !config.waypoints.showList)) return;
        var settings = config.waypoints;
        var client = Minecraft.getInstance();
        var player = client.player;
        List<WaypointSettings.Entry> entries = preview ? EXAMPLES : WaypointsModule.visible();
        if (entries.isEmpty() || (!preview && player == null)) return;
        int count = Math.min(entries.size(), settings.maxVisible);
        int contentY = config.hudTitle("waypoints") ? 22 : 0;
        int rowHeight = settings.showCoordinates ? 30 : 23;
        int width = 190, height = contentY + rowHeight * count + 3;
        var bounds=HudRenderer.begin(g, "waypoints", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (settings.background) HudStyle.panel(g, width, height, config);
            if (config.hudTitle("waypoints")) {
                HudStyle.strong(g, HudStyle.tr(config, "Метки", "Waypoints"), 9, 4, HudStyle.TEXT, settings.shadow);
                HudStyle.divider(g, 7, 19, width - 14);
            }
            for (int i = 0; i < count; i++) {
                var entry = entries.get(i);
                int y = contentY + i * rowHeight;
                if(!preview) {
                    double scale=HudRenderer.renderedScale("waypoints");
                    var hit=new HudRenderer.Bounds(bounds.x(),bounds.y()+(int)Math.round(y*scale),bounds.width(),(int)Math.ceil(rowHeight*scale));
                    hits.add(new Hit(entry.id,entry.scope,hit));
                    if(client.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen && !ru.bloodhelper.client.BloodHelperClient.isChatHudEditing()) {
                        double mx=client.mouseHandler.xpos()*client.getWindow().getGuiScaledWidth()/Math.max(1.,client.getWindow().getScreenWidth());
                        double my=client.mouseHandler.ypos()*client.getWindow().getGuiScaledHeight()/Math.max(1.,client.getWindow().getScreenHeight());
                        if(hit.contains(mx,my))UiDraw.roundedSolid(g,4,y,width-8,rowHeight-1,4,0x407E8DAA);
                    }
                }
                var camera = client.gameRenderer.mainCamera();
                double bearing = preview ? -35 : WaypointMath.bearing(player.getX(), player.getZ(), camera.yRot(), entry.x + .5, entry.z + .5);
                arrow(g, 14, y + 11, bearing, entry.color);
                double distance = preview ? 124 : WaypointMath.distance(player.getX(), player.getY(), player.getZ(), entry);
                String range = settings.showDistance ? Math.round(distance) + HudStyle.tr(config, " м", " m") : "";
                int rangeX = width - 7 - HudStyle.labelWidth(range);
                String name = preview ? HudStyle.tr(config, "Моя метка", "My waypoint") : entry.name;
                HudStyle.text(g, HudStyle.fit(name, Math.max(1, rangeX - 34)), 29, y + 5, HudStyle.TEXT, settings.shadow);
                HudStyle.label(g, range, rangeX, y + 6, HudStyle.MUTED, settings.shadow);
                if (settings.showCoordinates) HudStyle.label(g, entry.x + "  " + entry.y + "  " + entry.z,
                        29, y + 18, HudStyle.FAINT, settings.shadow);
            }
            if(!preview){drawnAt=System.nanoTime();connection=client.getConnection();screenWidth=client.getWindow().getGuiScaledWidth();screenHeight=client.getWindow().getGuiScaledHeight();}
        } finally { g.pose().popMatrix(); }
    }

    private static void arrow(GuiGraphicsExtractor g, int x, int y, double degrees, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float)Math.toRadians(degrees));
        UiDraw.rounded(g, -1, -5, 2, 12, 1, color);
        g.pose().pushMatrix(); g.pose().translate(0, -5); g.pose().rotate((float)(Math.PI / 4));
        UiDraw.rounded(g, 0, 0, 2, 7, 1, color); g.pose().popMatrix();
        g.pose().pushMatrix(); g.pose().translate(0, -5); g.pose().rotate((float)(-Math.PI / 4));
        UiDraw.rounded(g, -2, 0, 2, 7, 1, color); g.pose().popMatrix();
        g.pose().popMatrix();
    }
}
