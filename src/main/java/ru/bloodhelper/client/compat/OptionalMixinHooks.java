package ru.bloodhelper.client.compat;

import java.util.function.BooleanSupplier;

/** Records optional Lunar hooks without loading Minecraft from the mixin bootstrap. */
public final class OptionalMixinHooks {
    public static final int REQUIRE = BuildDistribution.LUNAR_CLIENT ? 0 : 1;
    static final Hook MOUSE_TURN = new Hook(), CAMERA_ROTATION = new Hook(), CROSSHAIR_SPRITE = new Hook(), CROSSHAIR_PERSPECTIVE = new Hook(), NAME_DISTANCE = new Hook();
    private OptionalMixinHooks() {}

    public static boolean freeLook() { return !BuildDistribution.LUNAR_CLIENT || MOUSE_TURN.available() && CAMERA_ROTATION.available(); }
    public static boolean crosshair() { return !BuildDistribution.LUNAR_CLIENT || CROSSHAIR_SPRITE.available(); }
    public static boolean nameDistance() { return !BuildDistribution.LUNAR_CLIENT || NAME_DISTANCE.available(); }
    public static boolean crosshairPerspective() {
        return !BuildDistribution.LUNAR_CLIENT || CROSSHAIR_SPRITE.available() && CROSSHAIR_PERSPECTIVE.available();
    }

    static final class Hook {
        private BooleanSupplier check;
        private boolean available;
        synchronized void register(BooleanSupplier check) { this.check = check; available = false; }
        synchronized boolean available() {
            if (check != null) {
                // MixinExtras applies WrapOperation AFTER the config plugin's postApply.
                // Evaluate on first game use, once the class has finished transforming.
                available = check.getAsBoolean();
                check = null; // Release the captured ASM tree, including on an absent call site.
            }
            return available;
        }
    }
}
