package ru.bloodhelper.client.compat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import static org.junit.jupiter.api.Assertions.*;

class LunarMixinPluginTest {
    @Test void mergedHandlerWithoutAnInvocationDoesNotEnableTheFeature() {
        var target = target();
        target.methods.add(new MethodNode(Opcodes.ACC_PRIVATE, "wrapOperation$abc$bloodhelper$mouseTurn", "()V", null, null));
        assertFalse(LunarMixinPlugin.invoked(target, "bloodhelper$mouseTurn"));
    }
    @Test void composedRenamedHandlerIsDetectedButOtherOwnersAndLookalikesAreNot() {
        var target = target();
        call(target, "OtherClass", "wrapOperation$abc$bloodhelper$mouseTurn");
        call(target, target.name, "wrapOperation$abc$bloodhelper$mouseTurnExtra");
        assertFalse(LunarMixinPlugin.invoked(target, "bloodhelper$mouseTurn"));
        call(target, target.name, "wrapOperation$abc$bloodhelper$mouseTurn");
        assertTrue(LunarMixinPlugin.invoked(target, "bloodhelper$mouseTurn"));
    }
    @Test void delayedMixinExtrasInjectionIsObservedAfterPluginPostApply() {
        var target = target();
        LunarMixinPlugin.register(target, "ru.bloodhelper.client.mixin.FreeLookMouseMixin");
        call(target, target.name, "wrapOperation$abc$bloodhelper$mouseTurn");
        assertTrue(OptionalMixinHooks.MOUSE_TURN.available());
    }
    @Test void unavailableClassCanRegisterLaterAndTheCheckRunsOnlyOnce() {
        var hook = new OptionalMixinHooks.Hook();
        assertFalse(hook.available());
        var calls = new AtomicInteger();
        hook.register(() -> { calls.incrementAndGet(); return true; });
        assertTrue(hook.available()); assertTrue(hook.available());
        assertEquals(1, calls.get());
    }
    @Test void missingSpriteDoesNotEnableCrosshairThroughPerspectiveAlone() {
        var target = target();
        call(target, target.name, "modifyExpressionValue$abc$bloodhelper$thirdPerson");
        LunarMixinPlugin.register(target, "ru.bloodhelper.client.mixin.CrosshairMixin");
        assertFalse(OptionalMixinHooks.CROSSHAIR_SPRITE.available());
        assertTrue(OptionalMixinHooks.CROSSHAIR_PERSPECTIVE.available());
        if (BuildDistribution.LUNAR_CLIENT) {
            assertFalse(OptionalMixinHooks.crosshair());
            assertFalse(OptionalMixinHooks.crosshairPerspective());
        }
    }
    @Test void lunarFreeLookRequiresBothCameraAndMouseHooks() {
        OptionalMixinHooks.MOUSE_TURN.register(() -> true);
        OptionalMixinHooks.CAMERA_ROTATION.register(() -> false);
        assertEquals(!BuildDistribution.LUNAR_CLIENT, OptionalMixinHooks.freeLook());
        OptionalMixinHooks.CAMERA_ROTATION.register(() -> true);
        assertTrue(OptionalMixinHooks.freeLook());
        OptionalMixinHooks.MOUSE_TURN.register(() -> false);
        assertEquals(!BuildDistribution.LUNAR_CLIENT, OptionalMixinHooks.freeLook());
    }
    @Test void unrelatedMixinsAreNeverDisabledByThePlugin() {
        var plugin = new LunarMixinPlugin();
        assertTrue(plugin.shouldApplyMixin("Gui", "BloodHelper.RequiredPrivacyMixin"));
        assertEquals(BuildDistribution.LUNAR_CLIENT ? 0 : 1, OptionalMixinHooks.REQUIRE);
    }
    private static ClassNode target() {
        var node = new ClassNode(); node.name = "ExampleTarget";
        node.methods.add(new MethodNode(Opcodes.ACC_PUBLIC, "render", "()V", null, null));
        return node;
    }
    private static void call(ClassNode node, String owner, String name) {
        node.methods.get(0).instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, "()V", false));
    }
}
