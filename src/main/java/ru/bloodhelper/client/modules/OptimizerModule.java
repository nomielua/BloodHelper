package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.OptimizerSettings;

public final class OptimizerModule {
    private static volatile OptimizerSettings.Snapshot active = new OptimizerSettings().snapshot();
    private static boolean rebuildPending;
    private static long rebuildAfter;
    private static Object level;
    private OptimizerModule() {}

    public static void settingsChanged() {
        var next = BloodHelperClient.config().optimizer.snapshot();
        var settings = BloodHelperClient.config().optimizer;
        DroppedItemFilter.configure(settings.enabled, settings.droppedItems);
        boolean geometryChanged = next.hideGrass() != active.hideGrass();
        active = next;
        if (geometryChanged) {
            rebuildPending = true;
            rebuildAfter = System.nanoTime() + 250_000_000L;
        }
    }

    public static void tick(Minecraft client) {
        if (level != client.level) {
            level = client.level;
            rebuildPending = false; // A new world builds its sections with the current snapshot.
        }
        if (rebuildPending && client.level != null && System.nanoTime() >= rebuildAfter) {
            rebuildPending = false;
            client.levelRenderer.invalidateCompiledGeometry(client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
        }
    }

    public static boolean hideGrass(Block block) {
        return active.hideGrass() && (block == Blocks.SHORT_GRASS || block == Blocks.TALL_GRASS
                || block == Blocks.FERN || block == Blocks.LARGE_FERN);
    }
    public static boolean hideSign(BlockPos pos) {
        var settings = active;
        return settings.signs() && settings.hideSign(distanceSquared(pos));
    }
    public static boolean hideSignText(BlockPos pos) {
        var settings = active;
        return settings.signs() && settings.hideSignText(distanceSquared(pos));
    }
    private static double distanceSquared(BlockPos pos) {
        var client = Minecraft.getInstance();
        if (client.level == null || pos == null) return Double.NaN;
        var camera = client.gameRenderer.mainCamera();
        if (!camera.isInitialized()) return Double.NaN;
        var origin = camera.position();
        double x = pos.getX() + .5 - origin.x, y = pos.getY() + .5 - origin.y, z = pos.getZ() + .5 - origin.z;
        return x*x + y*y + z*z;
    }
    public static boolean disableEntityShadows() { return active.disableEntityShadows(); }
    public static boolean skipParticle(ParticleOptions options) {
        if (!active.decorativeParticles()) return false;
        var type = options.getType();
        // Explicit ambient allowlist. Explosions, hits, potion effects and projectiles stay visible.
        return type == ParticleTypes.ASH || type == ParticleTypes.WHITE_ASH
                || type == ParticleTypes.CRIMSON_SPORE || type == ParticleTypes.WARPED_SPORE
                || type == ParticleTypes.MYCELIUM || type == ParticleTypes.SPORE_BLOSSOM_AIR
                || type == ParticleTypes.FALLING_SPORE_BLOSSOM
                || type == ParticleTypes.CHERRY_LEAVES || type == ParticleTypes.PALE_OAK_LEAVES;
    }
}
