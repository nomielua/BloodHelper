package ru.bloodhelper.client.compat;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Tracks targeted optional rendering hooks when Lunar replaces vanilla call sites. */
public final class LunarMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        return switch (name) {
            // Lunar draws player names independently of vanilla's NameTagSubmit records.
            case "BetterNameDistanceMixin", "BetterNameStyleMixin" -> !BuildDistribution.LUNAR_CLIENT;
            case "LunarNameTagMixin" -> BuildDistribution.LUNAR_CLIENT;
            default -> true;
        };
    }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}

    @Override public void postApply(String targetClassName, ClassNode target, String mixinClassName, IMixinInfo info) {
        if (!BuildDistribution.LUNAR_CLIENT) return;
        register(target, mixinClassName);
    }

    // Register lazy checks: late MixinExtras injections are not in the tree yet at postApply.
    static void register(ClassNode target, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        switch (name) {
            case "FreeLookMouseMixin" -> {
                OptionalMixinHooks.MOUSE_TURN.register(() -> check(target, "bloodhelper$mouseTurn", name, "FreeLook and Zoom mouse sensitivity"));
            }
            case "FreeLookCameraMixin" -> {
                OptionalMixinHooks.CAMERA_ROTATION.register(() -> check(target, "bloodhelper$camera", name, "FreeLook camera rotation"));
            }
            case "CrosshairMixin" -> {
                OptionalMixinHooks.CROSSHAIR_SPRITE.register(() -> check(target, "bloodhelper$crosshair", name, "BloodHelper crosshair (client crosshair retained)"));
                OptionalMixinHooks.CROSSHAIR_PERSPECTIVE.register(() -> check(target, "bloodhelper$thirdPerson", name, "Crosshair in F5"));
            }
            case "BetterNameDistanceMixin" -> {
                // ModifyConstant finishes before postApply, unlike late MixinExtras hooks.
                // Check now so a skipped distance limit also leaves a useful startup log.
                boolean present = check(target, "bloodhelper$nameDistance", name, "Extended name distance");
                OptionalMixinHooks.NAME_DISTANCE.register(() -> present);
            }
            default -> { }
        }
    }

    static boolean invoked(ClassNode target, String handler) {
        // A merged handler alone is not proof of a successful injection. Require an actual call.
        for (var method : target.methods) for (var instruction : method.instructions)
            if (instruction instanceof MethodInsnNode call && call.owner.equals(target.name)
                    && call.name.endsWith(handler)) return true;
        return false;
    }
    private static boolean check(ClassNode target, String handler, String mixin, String feature) {
        boolean present = invoked(target, handler);
        if (!present) LoggerFactory.getLogger("BloodHelper/Lunar").warn(
                "{}: vanilla call site was replaced; {} unavailable. Other required mixins remain checked.", mixin, feature);
        return present;
    }
}
