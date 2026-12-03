package ru.bloodhelper.client.modules;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Perspective projection with a near-plane guard; coordinates are camera relative for precision. */
public final class WaypointProjection {
    public record Point(float x, float y) {}
    private WaypointProjection() {}
    public static Point project(Matrix4f viewProjection, double x, double y, double z, int width, int height) {
        if(width<=0 || height<=0 || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))return null;
        Vector4f clip = viewProjection.transform(new Vector4f((float)x, (float)y, (float)z, 1));
        if (!Float.isFinite(clip.w) || clip.w <= .05f || !Float.isFinite(clip.x) || !Float.isFinite(clip.y) || !Float.isFinite(clip.z) || clip.z < -clip.w) return null;
        float nx = clip.x / clip.w, ny = clip.y / clip.w;
        if (nx < -1 || nx > 1 || ny < -1 || ny > 1) return null;
        return new Point((nx + 1) * width / 2, (1 - ny) * height / 2);
    }
}
