package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.modules.StreamerMode;
import ru.bloodhelper.client.modules.WaypointProjection;
import ru.bloodhelper.client.modules.WaypointsModule;

/** Own saved positions and one temporary block ping, in the same theme as the HUD. */
public final class WorldWaypoints {
    private static final Matrix4f transform = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static Object world;
    private static long captured;
    private static final List<ru.bloodhelper.client.modules.WaypointLabelLayout.Rect> occupied=new ArrayList<>();
    private static final List<Runnable> labels=new ArrayList<>();
    private static final List<HudRenderer.Bounds> drawn = new ArrayList<>();
    private WorldWaypoints() {}
    public static void capture(net.minecraft.client.renderer.state.level.CameraRenderState source, Matrix4f view, Matrix4f projection) {
        if (!BloodHelperClient.config().waypoints.enabled) { reset(); return; }
        transform.set(projection).mul(view);
        camera = source.pos; world = Minecraft.getInstance().level; captured = System.nanoTime();
    }
    public static void reset() { world = null; captured = 0; drawn.clear(); }
    public static void beginFrame() { drawn.clear(); }
    public static List<HudRenderer.Bounds> renderedBounds() { return List.copyOf(drawn); }
    public static void render(GuiGraphicsExtractor g, ClientConfig config) {
        drawn.clear();labels.clear();
        var mc = Minecraft.getInstance();
        if (!config.waypoints.showWorld || mc.level != world || world == null || mc.player == null
                || mc.gui.screen() != null || mc.gui.hud.isHidden() || StreamerMode.hideCoordinates()
                || System.nanoTime() - captured > 500_000_000L) return;
        occupied.clear();
        for(var b:HudRenderer.bounds().values()) if(b.x()>=0 && b.y()>=0)
            occupied.add(new ru.bloodhelper.client.modules.WaypointLabelLayout.Rect(b.x(),b.y(),b.width(),b.height()));
        var ping = WaypointsModule.ping();
        if (ping != null) {
            draw(g, config, ping.x(), ping.y(), ping.z(), HudStyle.tr(config, "Метка", "Ping"), config.accent,
                    (int)Math.ceil(WaypointsModule.pingSeconds()) + HudStyle.tr(config, " с", " s"));
        }
        for (var entry : WaypointsModule.visible().stream().sorted(java.util.Comparator.comparing(e->e.id)).toList())
            draw(g, config, entry.x + .5, entry.y + 1.15, entry.z + .5, entry.name, entry.color, "");
        // Complete every connector before painting any label, so no line crosses foreground text.
        try { for(var label:labels)label.run(); } finally {labels.clear();}
    }
    private static void draw(GuiGraphicsExtractor g, ClientConfig c, double x, double y, double z, String name, int color, String expiry) {
        var mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        var p = WaypointProjection.project(transform, x - camera.x, y - camera.y, z - camera.z, sw, sh);
        if (p == null) return;
        String label = HudStyle.fitStrong(name, 145);
        String detail = c.waypoints.showDistance
                ? Math.round(mc.player.position().distanceTo(new Vec3(x, y, z))) + HudStyle.tr(c, " м", " m") : "";
        if (c.waypoints.showCoordinates) detail += (detail.isEmpty() ? "" : " · ") + (int)Math.floor(x) + " " + (int)Math.floor(y - (expiry.isEmpty()?1.15:0) + .000001) + " " + (int)Math.floor(z);
        if (!expiry.isEmpty()) detail += (detail.isEmpty() ? "" : " · ") + expiry;
        int w = Math.max(65, Math.max(HudStyle.strongWidth(label), HudStyle.labelWidth(detail)) + 20);
        int h = detail.isEmpty() ? 24 : 39;
        float scale = (float)(.9 * c.waypoints.worldScale);
        int bw=(int)Math.ceil(w*scale),bh=(int)Math.ceil(h*scale);
        var placed=ru.bloodhelper.client.modules.WaypointLabelLayout.place(p.x(),p.y(),bw,bh,sw,sh,occupied);
        // Keep the true anchor visible even if a crowded/small viewport has no room for its label.
        UiDraw.roundedSolid(g,Math.round(p.x())-4,Math.round(p.y())-4,8,8,4,0xB012151C);
        UiDraw.roundedSolid(g,Math.round(p.x())-2,Math.round(p.y())-2,4,4,2,color);
        if(placed==null)return;
        int px=placed.x(),py=placed.y();occupied.add(placed);
        drawn.add(new HudRenderer.Bounds(px,py,bw,bh));
        int endX=(int)Math.round(Math.clamp(p.x(),px+4,px+bw-4));
        int endY=(int)Math.round(p.y()<py?py:py+bh);
        double dx=endX-p.x(),dy=endY-p.y(),length=Math.hypot(dx,dy);
        // A thin connector preserves meaning when collision avoidance moves the label.
        if(length>5) {
            g.pose().pushMatrix();
            try { g.pose().translate(p.x(),p.y());g.pose().rotate((float)Math.atan2(dy,dx));
                UiDraw.roundedSolid(g,0,0,(int)Math.ceil(length),1,0,UiDraw.alpha(color,155));
            } finally {g.pose().popMatrix();}
        }
        String shownDetail=detail;
        labels.add(()->{
        g.pose().pushMatrix();
        g.pose().translate(px, py); g.pose().scale(scale, scale);
        try {
            HudStyle.beginWidget();
            if (c.waypoints.background && c.background) HudStyle.panel(g, w, h, c);
            UiDraw.rounded(g, 5, 6, 2, h - 12, 1, color);
            HudStyle.strong(g, label, 12, 5, HudStyle.TEXT, c.waypoints.shadow);
            if (!shownDetail.isEmpty()) HudStyle.label(g, shownDetail, 12, 23, HudStyle.MUTED, c.waypoints.shadow);

        } finally { g.pose().popMatrix(); }
        });
    }
}
