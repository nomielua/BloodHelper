package ru.bloodhelper.client.visuals;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.WaypointProjection;

public final class WorldProjection {
    private static final Matrix4f matrix = new Matrix4f();
    private static final Matrix4f viewMatrix = new Matrix4f();
    private static final Quaternionf rotation = new Quaternionf();
    private static Vec3 camera = Vec3.ZERO;
    private static Object level;
    private static long captured;
    private static float focal;
    private record Visibility(Vec3 camera,long at,boolean visible) {}
    private static final java.util.Map<Vec3,Visibility> visibility = new java.util.LinkedHashMap<>();
    private static int rays;

    private WorldProjection() {}
    public static void capture(net.minecraft.client.renderer.state.level.CameraRenderState source, Matrix4f view, Matrix4f projection) {
        var c = BloodHelperClient.config();
        boolean lyrics = c.music.enabled && ("WORLD".equals(c.music.lyricsMode) || "BOTH".equals(c.music.lyricsMode));
        if (!c.legendaryVisualsEnabled() && !lyrics) { level = null; return; }
        if(level!=Minecraft.getInstance().level)visibility.clear();
        rays=0;
        viewMatrix.set(view); matrix.set(projection).mul(view); camera = source.pos; rotation.set(source.orientation);
        focal = Math.abs(projection.m11()); level = Minecraft.getInstance().level; captured = System.nanoTime();
    }
    public static boolean valid() { return level != null && level == Minecraft.getInstance().level; }
    public static Matrix4f view() { return viewMatrix; }
    public static double worldUnitsPerPixel(Vec3 at) {
        return 2*Math.max(.05,Math.abs(clip(at).w))/Math.max(1,focal*Minecraft.getInstance().getWindow().getHeight());
    }
    public static Vec3 camera() { return camera; }
    public static Quaternionf rotation() { return new Quaternionf(rotation); }
    public static float pixelHeight(Vec3 at, double meters) {
        Vector4f clip = clip(at);
        return clip.w <= .05f ? 0 : (float)(meters * focal * Minecraft.getInstance().getWindow().getGuiScaledHeight() / (2 * clip.w));
    }
    private static Vector4f clip(Vec3 p) { return matrix.transform(new Vector4f((float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z),1)); }
    public static WaypointProjection.Point projectUnbounded(Vec3 p) {
        Vector4f clip=clip(p);if(clip.w<=.05f)return null;
        var window=Minecraft.getInstance().getWindow();
        return new WaypointProjection.Point((clip.x/clip.w*.5f+.5f)*window.getGuiScaledWidth(),
                (.5f-clip.y/clip.w*.5f)*window.getGuiScaledHeight());
    }
    public static WaypointProjection.Point project(Vec3 p) {
        var w = Minecraft.getInstance().getWindow();
        return WaypointProjection.project(matrix,p.x-camera.x,p.y-camera.y,p.z-camera.z,w.getGuiScaledWidth(),w.getGuiScaledHeight());
    }
    public static boolean visible(Vec3 p) {
        var mc = Minecraft.getInstance();
        if (!valid() || mc.player == null) return false;
        long now=System.nanoTime();
        var cached=visibility.get(p);
        if(cached!=null&&now-cached.at<100_000_000L&&cached.camera.distanceToSqr(camera)<.02)return cached.visible;
        if(rays++>=128)return false;
        var hit = mc.level.clip(new ClipContext(camera,p,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
        boolean result=hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(p) < .08;
        if(visibility.size()>=512)visibility.remove(visibility.keySet().iterator().next());
        visibility.put(p,new Visibility(camera,now,result));return result;
    }
}
