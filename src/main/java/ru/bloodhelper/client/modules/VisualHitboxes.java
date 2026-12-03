package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import ru.bloodhelper.client.BloodHelperClient;

/** Depth-tested wireframes using vanilla render bounds; never changes collision or targeting. */
public final class VisualHitboxes {
    private static final HitboxVisibility VISIBILITY = new HitboxVisibility();
    private VisualHitboxes() {}
    public static boolean visible() { return VISIBILITY.visible(BloodHelperClient.config().hitboxes.enabled); }
    public static boolean toggleVisibility() { return VISIBILITY.toggle(BloodHelperClient.config().hitboxes.enabled); }
    public static void tick(Minecraft mc) {
        visible();
        if (!BloodHelperClient.config().hitboxes.enabled) return;
        if (mc.debugEntries.isCurrentlyEnabled(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES))
            mc.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES, net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.NEVER);
    }
    private static boolean direction(net.minecraft.world.entity.Entity entity, ru.bloodhelper.client.config.PlayerDisplaySettings.Hitboxes c) {
        return c.direction && (entity instanceof Player ? c.directionPlayers : entity instanceof LivingEntity ? c.directionMobs
                : entity instanceof ItemEntity ? c.directionItems : entity instanceof Projectile ? c.directionProjectiles : c.directionOthers);
    }
    public static void render(Frustum frustum, float partial) {
        var c = BloodHelperClient.config().hitboxes; var mc = Minecraft.getInstance();
        if (!visible() || mc.level == null || mc.player == null) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity.isInvisible() || entity.isRemoved() || entity == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            boolean show = entity instanceof Player ? c.players : entity instanceof LivingEntity ? c.mobs : entity instanceof ItemEntity ? c.items : entity instanceof Projectile ? c.projectiles : c.others;
            if (!show || mc.player.distanceToSqr(entity) > c.distance * c.distance) continue;
            var box = HitboxRenderBounds.interpolated(entity.getBoundingBox(), entity.position(), entity.getPosition(partial));
            var eyePosition = entity.getEyePosition(partial);
            var directionEnd = direction(entity, c) ? eyePosition.add(entity.getViewVector(partial).scale(c.directionLength)) : null;
            if (frustum != null && !frustum.isVisible(HitboxRenderBounds.culling(box, eyePosition, directionEnd))) continue;
            // Every eligible entity is drawn; a view-dependent first-128 limit loses nearby players in crowds.
            if (c.boxes) Gizmos.cuboid(box, GizmoStyle.stroke(c.color));
            if (c.eyeHeight && entity instanceof LivingEntity) {
                double eye = box.minY + entity.getEyeHeight();
                Gizmos.cuboid(new AABB(box.minX, eye - .005, box.minZ, box.maxX, eye + .005, box.maxZ), GizmoStyle.stroke(c.eyeColor));
            }
            if (direction(entity, c)) {
                var eye = entity.getEyePosition(partial);
                Gizmos.line(eye, eye.add(entity.getViewVector(partial).scale(c.directionLength)), c.directionColor);
            }
        }
    }
}
