package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.OpponentCooldownTracker;
import ru.bloodhelper.client.modules.OpponentCooldownTracker.AbilityIcon;

/** Frame-owned, depth-tested labels attached to vanilla's visible player nametags. */
public final class OpponentCooldownRenderer {
    public static final RenderStateDataKey<Label> LABEL =
            RenderStateDataKey.create(() -> "bloodhelper:opponent_cooldowns");
    private static final FontDescription FACE = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath("bloodhelper", "ui"));
    private static final Identifier ICON_ATLAS = Identifier.fromNamespaceAndPath(
            "bloodhelper", "dynamic/ability_pictograms");
    private static final int ICON_CELL = 64;
    private static final float ROW_HEIGHT = 14, WEAPON_SIZE = 12, ABILITY_SIZE = 10;
    private static TextureManager atlasOwner;
    private static long submittedLabels;

    public record Row(ItemStackRenderState item, AbilityIcon icon, Component text, int textWidth) {}
    public record Label(List<Row> rows, Component overflow, int overflowWidth, float width,
                        float scale, boolean background, boolean abilityIcons,
                        boolean shadow, int foreground, int iconColor, int backgroundColor) {}

    private OpponentCooldownRenderer() {}

    /** Real render submissions, for diagnostics that must not confuse extraction with a drawn frame. */
    public static long submittedLabelCount() { return submittedLabels; }

    public static void extract(Avatar avatar, AvatarRenderState state, float partialTick) {
        FabricRenderState extra = (FabricRenderState) state;
        extra.setData(LABEL, null);
        var client = Minecraft.getInstance();
        var config = BloodHelperClient.config();
        var settings = config.opponentCooldowns;
        if (!settings.enabled || !OpponentCooldownTracker.available(client) || client.gui.hud.isHidden()
                || !(avatar instanceof AbstractClientPlayer player) || player == client.player
                || player.isRemoved() || !player.isAlive() || player.isSpectator()
                || player.isInvisible() || player.isInvisibleTo(client.player)
                || state.nameTag == null || state.nameTagAttachment == null) return;
        double range = Double.isFinite(settings.maxDistance) ? Math.clamp(settings.maxDistance, 4, 64) : 32;
        if (!Double.isFinite(state.distanceToCameraSq) || state.distanceToCameraSq > range * range) return;
        var entries = OpponentCooldownTracker.snapshot(player.getUUID(), player.getId());
        if (entries.isEmpty()) return;

        // A visible label anchor alone must not reveal a player hidden behind a wall.
        var camera = client.gameRenderer.mainCamera();
        if (!camera.isInitialized()) return;
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 chest = player.getPosition(partialTick).add(0, player.getBbHeight() * .55, 0);
        if (!unobstructed(client, camera.position(), eye)
                && !unobstructed(client, camera.position(), chest)) return;

        int maximum = Math.clamp(settings.maxVisible, 1, 8);
        List<Row> rows = new ArrayList<>(maximum);
        int active = 0;
        float width = 0;
        for (var entry : entries) {
            if (entry.seconds() <= 0 || entry.item().isEmpty()) continue;
            active++;
            if (rows.size() >= maximum) continue;
            var item = new ItemStackRenderState();
            client.getItemModelResolver().updateForLiving(item, entry.item(), ItemDisplayContext.GUI, player);
            Component text = text(entry.seconds() + ("ru".equals(config.language) ? "с" : "s"));
            int textWidth = client.font.width(text);
            rows.add(new Row(item, entry.icon() == null ? AbilityIcon.ABILITY : entry.icon(), text, textWidth));
            width = Math.max(width, 3 + WEAPON_SIZE + 3 + (settings.abilityIcons ? ABILITY_SIZE + 2 : 0)
                    + textWidth + 4);
        }
        if (rows.isEmpty()) return;
        Component overflow = active > rows.size() ? text("+" + (active - rows.size())) : null;
        int overflowWidth = overflow == null ? 0 : client.font.width(overflow);
        width = Math.max(width, overflowWidth + 8);
        float scale = (float) (Double.isFinite(settings.scale) ? Math.clamp(settings.scale, .5, 2) : 1);
        extra.setData(LABEL, new Label(List.copyOf(rows), overflow, overflowWidth, width, scale,
                settings.background, settings.abilityIcons, config.textShadow && ru.bloodhelper.client.gui.RenderQuality.shadows(),
                ThemeColors.text(0xFFFFFFFF), ThemeColors.icon(0xFFFFFFFF), ThemeColors.surface(0xB8222428)));
    }

    private static Component text(String text) {
        return Component.literal(text).withStyle(style -> style.withFont(FACE));
    }

    private static boolean unobstructed(Minecraft client, Vec3 origin, Vec3 target) {
        return client.level.clip(new ClipContext(origin, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, client.getCameraEntity())).getType() == HitResult.Type.MISS;
    }

    public static void submit(AvatarRenderState state, PoseStack pose,
                              SubmitNodeCollector collector, CameraRenderState camera) {
        // A label extracted in a solo frame must not survive a switch to multiplayer/LAN.
        if (!BloodHelperClient.config().opponentCooldownsEnabled()
                || !OpponentCooldownTracker.available(Minecraft.getInstance())) {
            ((FabricRenderState)state).setData(LABEL, null);
            return;
        }
        Label label = ((FabricRenderState) state).getData(LABEL);
        if (label == null || state.nameTag == null || state.nameTagAttachment == null
                || state.isInvisible || state.isSpectator || !camera.initialized
                || Minecraft.getInstance().gui.hud.isHidden()) return;
        submittedLabels++;
        if (label.abilityIcons) ensureAtlas();
        Vec3 attachment = state.nameTagAttachment;
        float height = label.rows.size() * ROW_HEIGHT + (label.overflow != null ? 11 : 0);
        pose.pushPose();
        double scoreboard = state.scoreText == null ? 0 : 9 * 1.15 * .025;
        pose.translate(attachment.x, attachment.y + .5 + scoreboard, attachment.z);
        pose.rotate(camera.orientation);
        pose.scale(.025f * label.scale, -.025f * label.scale, .025f * label.scale);
        // Keep the bottom edge above vanilla's nickname even when the label is enlarged.
        float bottom = (state.showExtraEars ? -10 : 0) / label.scale - 3 / label.scale;
        float top = bottom - height, left = -label.width / 2;
        if (label.background) background(collector, pose, left, top, label.width, height, label.backgroundColor);
        for (int index = 0; index < label.rows.size(); index++) {
            Row row = label.rows.get(index);
            float y = top + index * ROW_HEIGHT;
            float x = left + 3;
            pose.pushPose();
            pose.translate(x + WEAPON_SIZE / 2, y + ROW_HEIGHT / 2, .02f);
            pose.scale(WEAPON_SIZE, -WEAPON_SIZE, WEAPON_SIZE);
            row.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
            x += WEAPON_SIZE + 3;
            if (label.abilityIcons) {
                pictogram(collector, pose, row.icon, x, y + 2, ABILITY_SIZE, label.iconColor, state.lightCoords);
                x += ABILITY_SIZE + 2;
            }
            collector.submitText(pose, x, y + 3, row.text.getVisualOrderText(), label.shadow,
                    Font.DisplayMode.NORMAL, state.lightCoords, label.foreground, 0, 0);
        }
        if (label.overflow != null) collector.submitText(pose, -label.overflowWidth / 2f,
                top + label.rows.size() * ROW_HEIGHT + 1, label.overflow.getVisualOrderText(), label.shadow,
                Font.DisplayMode.NORMAL, state.lightCoords, label.foreground, 0, 0);
        pose.popPose();
    }

    private static void background(SubmitNodeCollector collector, PoseStack pose, float x, float y,
                                   float width, float height, int color) {
        collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (matrix, vertices) -> {
            float r = 2;
            quad(vertices, matrix, x + r, y, x + width - r, y + height, color);
            quad(vertices, matrix, x, y + r, x + r, y + height - r, color);
            quad(vertices, matrix, x + width - r, y + r, x + width, y + height - r, color);
            for (int corner = 0; corner < 4; corner++) {
                float cx = corner == 0 || corner == 3 ? x + r : x + width - r;
                float cy = corner < 2 ? y + r : y + height - r;
                double start = Math.PI + corner * Math.PI / 2;
                for (int segment = 0; segment < 8; segment++) {
                    double a = start + segment * Math.PI / 16, b = a + Math.PI / 16;
                    vertex(vertices, matrix, cx, cy, color);
                    vertex(vertices, matrix, cx + (float) Math.cos(b) * r, cy + (float) Math.sin(b) * r, color);
                    vertex(vertices, matrix, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, color);
                    vertex(vertices, matrix, cx, cy, color);
                }
            }
        });
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, float x1, float y1, float x2, float y2, int color) {
        vertex(out, pose, x1, y1, color); vertex(out, pose, x1, y2, color);
        vertex(out, pose, x2, y2, color); vertex(out, pose, x2, y1, color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, int color) {
        out.addVertex(pose, x, y, -.04f).setColor(color).setLight(0xF000F0);
    }

    private static void pictogram(SubmitNodeCollector collector, PoseStack pose, AbilityIcon icon,
                                  float x, float y, float size, int color, int light) {
        float u1 = icon.ordinal() / (float) AbilityIcon.values().length;
        float u2 = (icon.ordinal() + 1) / (float) AbilityIcon.values().length;
        collector.submitCustomGeometry(pose, RenderTypes.text(ICON_ATLAS), (matrix, vertices) -> {
            vertices.addVertex(matrix, x, y, .01f).setColor(color).setUv(u1, 0).setLight(light);
            vertices.addVertex(matrix, x, y + size, .01f).setColor(color).setUv(u1, 1).setLight(light);
            vertices.addVertex(matrix, x + size, y + size, .01f).setColor(color).setUv(u2, 1).setLight(light);
            vertices.addVertex(matrix, x + size, y, .01f).setColor(color).setUv(u2, 0).setLight(light);
        });
    }

    /** Original 24-unit vector paths rasterized once at 64 px, sampled bilinearly at any label size. */
    private static void ensureAtlas() {
        var manager = Minecraft.getInstance().getTextureManager();
        if (atlasOwner == manager) return;
        AbilityIcon[] icons = AbilityIcon.values();
        NativeImage pixels = new NativeImage(icons.length * ICON_CELL, ICON_CELL, false);
        for (AbilityIcon icon : icons) {
            List<Stroke> path = path(icon);
            for (int y = 0; y < ICON_CELL; y++) for (int x = 0; x < ICON_CELL; x++) {
                double px = (x + .5) * 24 / ICON_CELL, py = (y + .5) * 24 / ICON_CELL;
                double distance = Double.POSITIVE_INFINITY;
                for (Stroke stroke : path) distance = Math.min(distance, stroke.distance(px, py));
                int alpha = (int) Math.round(255 * Math.clamp((1.05 + .1875 - distance) / .375, 0, 1));
                pixels.setPixel(icon.ordinal() * ICON_CELL + x, y, alpha << 24 | 0xFFFFFF);
            }
        }
        manager.register(ICON_ATLAS, new SmoothIconTexture(pixels));
        atlasOwner = manager;
    }

    private static final class SmoothIconTexture extends DynamicTexture {
        SmoothIconTexture(NativeImage pixels) {
            super(() -> "BLOODHELPER ability pictograms", pixels);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    private record Stroke(double x1, double y1, double x2, double y2) {
        double distance(double x, double y) {
            double dx = x2 - x1, dy = y2 - y1;
            double t = Math.clamp(((x - x1) * dx + (y - y1) * dy) / Math.max(.00001, dx * dx + dy * dy), 0, 1);
            return Math.hypot(x - x1 - t * dx, y - y1 - t * dy);
        }
    }

    private static List<Stroke> path(AbilityIcon icon) {
        List<Stroke> strokes = new ArrayList<>();
        switch (icon) {
            case BOOST -> {
                line(strokes, 12, 20, 12, 4); line(strokes, 5, 11, 12, 4); line(strokes, 12, 4, 19, 11);
                line(strokes, 5, 20, 8, 20); line(strokes, 16, 20, 19, 20);
            }
            case TELEPORT -> {
                ellipse(strokes, 8, 12, 4, 8, 0, Math.PI * 2);
                line(strokes, 10, 12, 21, 12); line(strokes, 17, 8, 21, 12); line(strokes, 21, 12, 17, 16);
            }
            case SHADOW -> {
                ellipse(strokes, 12, 12, 8, 8, Math.PI * .47, Math.PI * 1.9);
                ellipse(strokes, 17, 8, 8, 8, Math.PI * .51, Math.PI * 1.06);
                line(strokes, 18, 2, 18, 6); line(strokes, 16, 4, 20, 4);
            }
            case SHIELD -> {
                line(strokes, 4, 5, 12, 2); line(strokes, 12, 2, 20, 5);
                line(strokes, 20, 5, 19, 13); line(strokes, 19, 13, 16, 18);
                line(strokes, 16, 18, 12, 21); line(strokes, 12, 21, 8, 18);
                line(strokes, 8, 18, 5, 13); line(strokes, 5, 13, 4, 5);
            }
            case SHRINK -> {
                line(strokes, 3, 3, 9, 9); line(strokes, 9, 4, 9, 9); line(strokes, 4, 9, 9, 9);
                line(strokes, 21, 21, 15, 15); line(strokes, 15, 20, 15, 15); line(strokes, 20, 15, 15, 15);
                line(strokes, 21, 3, 15, 9); line(strokes, 15, 4, 15, 9); line(strokes, 20, 9, 15, 9);
                line(strokes, 3, 21, 9, 15); line(strokes, 9, 20, 9, 15); line(strokes, 4, 15, 9, 15);
            }
            case REAP -> {
                line(strokes, 7, 21, 14, 3); line(strokes, 8, 6, 14, 3);
                line(strokes, 14, 3, 19, 6); line(strokes, 19, 6, 21, 12);
                line(strokes, 21, 12, 17, 9); line(strokes, 17, 9, 11, 8);
            }
            case WAVE -> {
                for (int row = 0; row < 3; row++) for (int i = 0; i < 24; i++) {
                    double x1 = 3 + i * .75, x2 = x1 + .75;
                    line(strokes, x1, 6 + row * 6 + Math.sin((x1 - 3) / 18 * Math.PI * 2) * 1.8,
                            x2, 6 + row * 6 + Math.sin((x2 - 3) / 18 * Math.PI * 2) * 1.8);
                }
            }
            case ABILITY -> {
                line(strokes, 12, 3, 20, 12); line(strokes, 20, 12, 12, 21);
                line(strokes, 12, 21, 4, 12); line(strokes, 4, 12, 12, 3);
                line(strokes, 12, 10, 12, 14);
            }
        }
        return strokes;
    }

    private static void line(List<Stroke> out, double x1, double y1, double x2, double y2) {
        out.add(new Stroke(x1, y1, x2, y2));
    }

    private static void ellipse(List<Stroke> out, double x, double y, double rx, double ry, double start, double end) {
        for (int i = 0; i < 48; i++) {
            double a = start + (end - start) * i / 48, b = start + (end - start) * (i + 1) / 48;
            line(out, x + Math.cos(a) * rx, y + Math.sin(a) * ry, x + Math.cos(b) * rx, y + Math.sin(b) * ry);
        }
    }
}
