package ru.bloodhelper.client.lyrics;

import org.joml.Quaternionfc;
import org.joml.Vector3d;

/** Spawn geometry in the complete camera basis; evaluated only for a new cue. */
final class KineticLyricsLayout {
    private KineticLyricsLayout() { }

    static Vector3d offset(Quaternionfc camera, double distance, double angle, double height) {
        return new Vector3d(Math.sin(angle) * distance, height, -Math.cos(angle) * distance).rotate(new org.joml.Quaterniond(camera));
    }

    static double visibleFraction(double requestedDistance, double hitDistance) {
        // Leave room for the text plane before the hit, rather than embedding it
        // in the surface. Scale text by the same fraction to retain its size.
        if (requestedDistance <= 0) return 1;
        return Math.clamp((hitDistance - .16) / requestedDistance, .03, 1);
    }
}
