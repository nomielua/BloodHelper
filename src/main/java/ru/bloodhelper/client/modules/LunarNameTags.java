package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Team;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.compat.BuildDistribution;
import ru.bloodhelper.client.config.NameVisibilitySettings;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.tiers.TierDisplay;

/**
 * Lunar edition: snapshot loaded players, then draw vanilla-font billboards in the world pass.
 * Does not rely on NameTagSubmit accessors, a 4096 constant, or Lunar's nametag queue.
 */
public final class LunarNameTags {
    private static final Logger LOG = LoggerFactory.getLogger("BloodHelper/LunarNames");
    private record Label(Component name, Component score, Matrix4f pose, boolean discrete,
                         int light, int color, int background, double distanceSquared) {}
    private record Frame(LevelRenderState owner, List<Label> labels) {}
    private static Frame frame;
    private static ByteBufferBuilder memory;
    private static MultiBufferSource.BufferSource buffers;
    private static boolean reportedDraw;
    private static int drawnLastFrame;
    private static String reportedStatus = "";

    private LunarNameTags() {}

    public static void register() {
        if (!BuildDistribution.LUNAR_CLIENT) return;
        WorldRenderEvents.END_EXTRACTION.register(LunarNameTags::extract);
        WorldRenderEvents.END_MAIN.register(LunarNameTags::draw);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            String status = !ConfigStore.get().betterNameVisibility.enabled ? "disabled"
                    : !BetterNameVisibilityModule.active() ? "blocked by module policy / Safe Mode"
                    : StreamerMode.hideNametags() ? "hidden by streamer mode"
                    : client.level == null ? "waiting for a world"
                    : client.options.hideGui ? "hidden by F1" : "enabled";
            if (!status.equals(reportedStatus)) { reportedStatus = status; LOG.info("Player-name rendering: {}", status); }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> beginFrame());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            beginFrame();
            if (memory != null) memory.close();
            memory = null;
            buffers = null;
        });
        LOG.info("Independent player-name renderer registered (Minecraft 1.21.11, BloodHelper 1.2.0 Lunar)");
        if (FabricLoader.getInstance().isModLoaded("name_visibility"))
            LOG.warn("Separate Better Name Visibility is installed; its settings are independent of BloodHelper. Use one name-visibility module.");
    }

    /** Called at renderLevel HEAD, so no previous-world/frame snapshot can suppress native names. */
    public static void beginFrame() { frame = null; drawnLastFrame = 0; }

    private static boolean active() {
        var mc = Minecraft.getInstance();
        return BuildDistribution.LUNAR_CLIENT && mc.level != null && mc.player != null
                && !mc.options.hideGui && !StreamerMode.hideNametags()
                && BetterNameVisibilityModule.active();
    }

    public static boolean ownsCurrentFrame() { return frame != null && active(); }
    public static int drawnLastFrame() { return drawnLastFrame; }
    public static int extractedLastFrame() { return frame == null ? 0 : frame.labels.size(); }

    private static void extract(WorldExtractionContext context) {
        if (!active() || !context.camera().isInitialized()) return;
        var mc = Minecraft.getInstance();
        var settings = BetterNameVisibilityModule.settings();
        var camera = context.camera();
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        List<Label> labels = new ArrayList<>();
        // Deliberately use loaded players, not entityRenderStates: Lunar/culling may omit a name
        // before the vanilla renderer sees it. There is no nearest-two or arbitrary count limit.
        for (var player : context.world().players()) {
            Vec3 position = player.getPosition(partial);
            double distance = position.distanceToSqr(camera.position());
            if (!eligible(player, distance, settings.unlimitedDistance)) continue;
            Vec3 anchor = player.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, player.getYRot(partial));
            if (anchor == null) continue;
            Vec3 relative = position.add(anchor.x,
                    LunarNamePlacement.anchorHeight(anchor.y, player.getBbHeight()), anchor.z).subtract(camera.position());
            float scale = .025f * NameVisibilitySettings.scale(Math.sqrt(distance), settings.distantScale);
            // END_MAIN already has the view rotation in RenderSystem's model-view stack.
            // These vertices must remain camera-relative world coordinates, not view coordinates.
            Matrix4f pose = LunarNamePlacement.pose(relative, camera.rotation(), scale, mc.font.lineHeight);
            if (player.getGameProfile().name().equals("deadmau5")) pose.translate(0, -10, 0);
            Component name = TierDisplay.decorate(player.getGameProfile().name(), player.getDisplayName().copy(), false);
            Component score = score(player, distance);
            if (settings.disableTeamColors) {
                name = BetterNameVisibilityModule.withoutTeamColors(name);
                if (score != null) score = BetterNameVisibilityModule.withoutTeamColors(score);
            }
            name=ru.bloodhelper.client.circles.BloodstoneCircles.rewrite(name,false);
            var palette=ru.bloodhelper.client.cosmetic.CosmeticNames.palette(player.getUUID(),player.getGameProfile().name(),
                    StreamerMode.hideNickname()||StreamerMode.hideNametags());
            if(palette.isPresent())name=ru.bloodhelper.client.cosmetic.CosmeticNameText.color(name,player.getGameProfile().name(),palette.get(),System.currentTimeMillis());
            int light = settings.fullbright ? BetterNameVisibilityModule.FULL_BRIGHT
                    : mc.getEntityRenderDispatcher().getPlayerRenderer(player).getPackedLightCoords(player, partial);
            labels.add(new Label(name, score, pose, player.isDiscrete(), light,
                    settings.foreground(), settings.background(), distance));
        }
        // Far-to-near makes overlapping translucent labels stable as the camera moves.
        labels.sort(Comparator.comparingDouble(Label::distanceSquared).reversed());
        frame = new Frame(context.worldState(), List.copyOf(labels));
    }

    private static boolean eligible(AbstractClientPlayer player, double distance, boolean extended) {
        var mc = Minecraft.getInstance();
        if (player == mc.player || player == mc.getCameraEntity() || player.isRemoved()
                || !player.isAlive() || player.isSpectator() || player.isVehicle()
                || !LunarNameVisibility.inRange(distance, player.isDiscrete(), extended)) return false;
        // Preserve the server's explicit per-entity name flag as well as scoreboard-team rules.
        if (!player.shouldShowName() && !(player.hasCustomName() && mc.crosshairPickEntity == player)) return false;
        var team = player.getTeam();
        var viewerTeam = mc.player.getTeam();
        return LunarNameVisibility.teamAllows(team == null ? Team.Visibility.ALWAYS : team.getNameTagVisibility(),
                viewerTeam != null, team != null && team.isAlliedTo(viewerTeam),
                !player.isInvisibleTo(mc.player), team != null && team.canSeeFriendlyInvisibles());
    }

    private static Component score(AbstractClientPlayer player, double distance) {
        if (distance >= 100) return null;
        var board = player.level().getScoreboard();
        var objective = board.getDisplayObjective(DisplaySlot.BELOW_NAME);
        if (objective == null) return null;
        return ReadOnlyScoreInfo.safeFormatValue(board.getPlayerScoreInfo(player, objective),
                objective.numberFormatOrDefault(StyledFormat.NO_STYLE)).append(" ").append(objective.getDisplayName());
    }

    private static void draw(WorldRenderContext context) {
        Frame current = frame;
        if (current == null || current.owner != context.worldState() || !active() || current.labels.isEmpty()) return;
        if (buffers == null) {
            memory = new ByteBufferBuilder(64 * 1024);
            buffers = MultiBufferSource.immediate(memory);
        }
        var font = Minecraft.getInstance().font;
        for (Label label : current.labels) {
            Matrix4f pose = new Matrix4f(label.pose);
            if (label.score != null) {
                line(font, label.score, pose, label);
                pose.translate(0, -font.lineHeight * 1.15f, 0);
            }
            line(font, label.name, pose, label);
        }
        buffers.endBatch();
        drawnLastFrame = current.labels.size();
        if (!reportedDraw) {
            reportedDraw = true;
            LOG.info("Independent player names drawn: {}. Color, background, light, scale and distance use BloodHelper settings.", drawnLastFrame);
        }
    }

    private static void line(Font font, Component text, Matrix4f pose, Label label) {
        font.drawInBatch(text, -font.width(text) / 2f, 0, label.color, false, pose, buffers,
                label.discrete ? Font.DisplayMode.NORMAL : Font.DisplayMode.SEE_THROUGH, label.background, label.light);
    }
}
