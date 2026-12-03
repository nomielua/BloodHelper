package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.EntityHitResult;
import ru.bloodhelper.client.BloodHelperClient;

public final class PlayerMetrics {
    public static final CombatMetrics COMBAT = new CombatMetrics();
    public static final ClickWindow LEFT = new ClickWindow(), RIGHT = new ClickWindow();
    public static final ClickWindow MIDDLE = new ClickWindow();
    private static Object world;
    private static long lastTick, elapsed;
    private static net.minecraft.world.phys.Vec3 previous;
    private static double speed;
    private PlayerMetrics() {}
    public static void tick(Minecraft mc) {
        if (!ru.bloodhelper.client.policy.ClientControlPolicy.enabled()) { reset(); return; }
        long now = System.nanoTime();
        if (!BloodHelperClient.config().comboCounter.enabled) COMBAT.reset();
        if (mc.level != world) { COMBAT.reset(); previous = null; lastTick = 0; world = mc.level; }
        if (mc.player == null) return;
        if (lastTick != 0 && !mc.isPaused()) elapsed += Math.max(0L, now - lastTick);
        lastTick = now;
        var pos = mc.player.position();
        if (previous != null && !mc.isPaused()) {
            double dx = pos.x - previous.x, dz = pos.z - previous.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            speed = distance > 8 ? 0 : distance * 20;
        } else speed = 0;
        previous = pos;
        if (mc.player.isDeadOrDying()) { COMBAT.reset(); }
    }
    public static long seconds() { return elapsed / 1_000_000_000L; }
    public static double speed() { return speed; }
    public static void click(int button, int action) {
        if (!ru.bloodhelper.client.policy.ClientControlPolicy.enabled()) return;
        var mc = Minecraft.getInstance();
        if (action != 1 || mc.player == null || mc.gui.screen() != null || !mc.isWindowActive()) return;
        if (button == 0) LEFT.press(System.nanoTime()); else if (button == 1) RIGHT.press(System.nanoTime()); else if (button == 2) MIDDLE.press(System.nanoTime());
    }
    public static void attack(Entity target) {
        var mc = Minecraft.getInstance(); var c = BloodHelperClient.config();
        if (mc.player == null || !c.comboCounter.enabled) return;
        boolean isPlayer = target instanceof Player;
        if (!isPlayer && (!c.comboCounter.enabled || c.comboCounter.playersOnly)) return;
        var eye = mc.player.getEyePosition();
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() == target) {
            long now = System.nanoTime(); double distance = eye.distanceTo(hit.getLocation());
            if (c.comboCounter.enabled && (isPlayer || !c.comboCounter.playersOnly)) COMBAT.attack(target.getId(), distance, now);
        }
    }
    public static void damage(Entity victim, DamageSource source) {
        if (!ru.bloodhelper.client.policy.ClientControlPolicy.enabled()) return;
        var mc = Minecraft.getInstance(); if (mc.player == null) return;
        if (victim == mc.player) { COMBAT.reset(); return; }
        COMBAT.confirmed(victim.getId(), source.getEntity() == mc.player && source.getDirectEntity() == mc.player,
                System.nanoTime(), BloodHelperClient.config().comboCounter.timeoutSeconds * 1_000_000_000L);
    }
    public static void reset() { COMBAT.reset(); LEFT.reset(); RIGHT.reset(); MIDDLE.reset(); previous = null; lastTick = elapsed = 0; speed = 0; world = null; }
}
