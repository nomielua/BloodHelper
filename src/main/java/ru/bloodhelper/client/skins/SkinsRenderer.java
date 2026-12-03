package ru.bloodhelper.client.skins;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;

/** Renders bundled costumes for the local third-person body and opted-in shared profiles. */
public final class SkinsRenderer {
    private static final java.util.Map<String, Identifier> TEXTURES = new java.util.concurrent.ConcurrentHashMap<>();
    private static Identifier texture(SkinMesh mesh, SkinMesh.Surface surface) {
        return TEXTURES.computeIfAbsent(mesh.textures()[surface.material()],
                path -> Identifier.fromNamespaceAndPath("bloodhelper", path));
    }
    private SkinsRenderer() {}

    public static SkinMesh selected(Object value) {
        if (!(value instanceof AvatarRenderState state)) return null;
        var mc = Minecraft.getInstance();
        var settings = BloodHelperClient.config().skins;
        if ((!settings.enabled && !settings.showOthers) || mc.player == null || state.isSpectator || state.isInvisible) return null;
        if(state.id==mc.player.getId())return settings.enabled&&!mc.options.getCameraType().isFirstPerson()?SkinMesh.get(settings.character):null;
        if(!settings.showOthers||mc.level==null)return null;
        var entity=mc.level.getEntity(state.id);
        if(!(entity instanceof net.minecraft.world.entity.player.Player player))return null;
        String model=SharedSkins.model(player.getUUID(),player.getGameProfile().name());
        return model.isEmpty()?null:SkinMesh.get(model);
    }

    public static boolean heldItems(Object state) { return BloodHelperClient.config().skins.heldItems && selected(state)==SkinMesh.get("RUDY"); }

    public static void submit(SkinMesh mesh, AvatarRenderState state, PlayerModel model, PoseStack poses,
                              SubmitNodeCollector collector, int light, int overlay, int tint, int outline) {
        // Capture animation in the submitted pose, never read a mutable player/model in the deferred callback.
        model.setupAnim(state);
        boolean veriti = mesh == SkinMesh.get("VERITI");
        var motion = veriti ? VeritiAnimation.capture(state.ageInTicks) : null;
        for (int index = 0; index < mesh.bones().length; index++) {
            if (veriti && index != (motion.mouthOpen() ? 1 : 0)) continue;
            var bone = mesh.bones()[index];
            if (bone.surfaces().length == 0) continue;
            poses.pushPose();
            try {
                if (veriti) {
                    poses.translate(bone.x(), bone.y() + motion.y(), bone.z());
                    poses.scale(motion.scaleX(), motion.scaleY(), motion.scaleZ());
                    poses.mulPose(Axis.XP.rotation(motion.rotation()));
                    poses.translate(-bone.x(), -bone.y(), -bone.z());
                } else animate(poses, bone, index, model);
                for (var surface : bone.surfaces()) {
                    var texture = texture(mesh, surface);
                    collector.submitCustomGeometry(poses, RenderTypes.entityCutoutNoCull(texture),
                            (pose, vertices) -> draw(surface, pose, vertices, light, overlay, tint));
                    if (outline != 0)
                        collector.submitCustomGeometry(poses, RenderTypes.outline(texture),
                                (pose, vertices) -> draw(surface, pose, vertices, light, overlay, outline));
                }
            } finally { poses.popPose(); }
        }
    }

    private static ModelPart part(PlayerModel model, int index) {
        return switch (index) {
            case 0 -> model.body; case 1 -> model.head; case 2 -> model.leftArm;
            case 3 -> model.rightArm; case 4 -> model.leftLeg; default -> model.rightLeg;
        };
    }

    private static void animate(PoseStack poses, SkinMesh.Bone bone, int index, PlayerModel model) {
        ModelPart part = part(model, index);
        // Vanilla supplies walking, head tracking, sneaking, riding and item-use rotations.
        float restX = index == 2 ? 5 : index == 3 ? -5 : index == 4 ? 1.9f : index == 5 ? -1.9f : 0;
        float restY = index == 2 || index == 3 ? 2 : index >= 4 ? 12 : 0;
        poses.translate((part.x - restX) / 16f, (part.y - restY) / 16f, part.z / 16f);
        poses.translate(bone.x(), bone.y(), bone.z());
        if (part.zRot != 0) poses.mulPose(Axis.ZP.rotation(part.zRot));
        if (part.yRot != 0) poses.mulPose(Axis.YP.rotation(part.yRot));
        if (part.xRot != 0) poses.mulPose(Axis.XP.rotation(part.xRot));
        poses.translate(-bone.x(), -bone.y(), -bone.z());
    }

    private static void draw(SkinMesh.Surface surface, PoseStack.Pose pose, VertexConsumer target,
                             int light, int overlay, int tint) {
        float[] v = surface.vertices();
        for (int p = 0; p < v.length; p += 8) {
            target.addVertex(pose, v[p], v[p+1], v[p+2]).setColor(tint).setUv(v[p+6], v[p+7])
                    .setOverlay(overlay).setLight(light).setNormal(pose, v[p+3], v[p+4], v[p+5]);
        }
    }
}
