package ru.bloodhelper.client.modules;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.SpatialAttributeInterpolator;
import net.minecraft.world.attribute.WeatherAttributes;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.timeline.Timelines;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.WorldVisualSettings;

/**
 * A separate, camera-only view of the native environment stack. The actual level,
 * its environment system, biome data, time, weather and light engine are never changed.
 */
public final class WorldVisuals {
    private static final List<EnvironmentAttribute<?>> VISUAL_ATTRIBUTES = List.of(
            EnvironmentAttributes.FOG_COLOR, EnvironmentAttributes.FOG_START_DISTANCE,
            EnvironmentAttributes.FOG_END_DISTANCE, EnvironmentAttributes.SKY_FOG_END_DISTANCE,
            EnvironmentAttributes.CLOUD_FOG_END_DISTANCE, EnvironmentAttributes.WATER_FOG_COLOR,
            EnvironmentAttributes.WATER_FOG_START_DISTANCE, EnvironmentAttributes.WATER_FOG_END_DISTANCE,
            EnvironmentAttributes.SKY_COLOR, EnvironmentAttributes.SUNRISE_SUNSET_COLOR,
            EnvironmentAttributes.CLOUD_COLOR, EnvironmentAttributes.SUN_ANGLE,
            EnvironmentAttributes.MOON_ANGLE, EnvironmentAttributes.STAR_ANGLE,
            EnvironmentAttributes.STAR_BRIGHTNESS, EnvironmentAttributes.SKY_LIGHT_COLOR,
            EnvironmentAttributes.SKY_LIGHT_FACTOR);
    private static ClientLevel observedLevel;
    private static EnvironmentAttributeSystem visualEnvironment;
    private static Snapshot observed;
    private static volatile Biome tintBiome;
    private static float samplePartialTick;
    private static long sampledGameTime = Long.MIN_VALUE;
    private static long sampledDayTime = Long.MIN_VALUE;

    private record Snapshot(boolean time, int ticks, boolean weather, String precipitation, int intensity,
                            boolean ambience, String biome) {
        static Snapshot of(WorldVisualSettings s) {
            return new Snapshot(s.timeEnabled, s.selectedTime(), s.weatherEnabled, s.weather,
                    s.precipitationPercent, s.ambienceEnabled, s.biome);
        }
    }

    private WorldVisuals() {}
    public static WorldVisualSettings settings() { return BloodHelperClient.config().worldVisuals; }

    public static boolean isVisualAttribute(EnvironmentAttribute<?> attribute) {
        return VISUAL_ATTRIBUTES.contains(attribute);
    }

    /** The selected biome comes from the connected world's synced registry, including custom biomes. */
    private static Biome resolveBiome(ClientLevel level, String biome) {
        Identifier id = Identifier.tryParse(biome == null ? "" : biome);
        return id == null ? null : level.registryAccess().lookupOrThrow(Registries.BIOME).getValue(id);
    }

    public static void tick(Minecraft client) {
        if (client.level == null) { reset(); return; }
        configure(client);
        if (visualEnvironment != null) visualEnvironment.invalidateTickCache();
    }

    private static void configure(Minecraft client) {
        ClientLevel level = client.level;
        if (level == null) return;
        Snapshot next = Snapshot.of(settings());
        if (level == observedLevel && next.equals(observed)) return;
        Biome oldTint = tintBiome;
        boolean sameLevel = level == observedLevel;
        observedLevel = level;
        observed = next;
        tintBiome = next.ambience ? resolveBiome(level, next.biome) : null;
        visualEnvironment = null;
        sampledGameTime = sampledDayTime = Long.MIN_VALUE;
        if (next.time || next.weather || tintBiome != null) visualEnvironment = createEnvironment(level);
        // Chunk vertex colors are cached. Rebuild once when the selected palette changes,
        // including disabling the module; never alter blocks or their biome containers.
        if (sameLevel && oldTint != tintBiome) {
            level.clearTintCaches();
            client.levelRenderer.invalidateCompiledGeometry(client.level, client.options, client.gameRenderer.mainCamera(), client.getBlockColors());
        }
    }

    private static EnvironmentAttributeSystem createEnvironment(ClientLevel level) {
        var builder = EnvironmentAttributeSystem.builder().addConstantLayer(level.dimensionType().attributes());
        Biome selected = tintBiome;
        if (selected != null) builder.addConstantLayer(selected.getAttributes());
        else for (var attribute : VISUAL_ATTRIBUTES) addActualBiomeLayer(builder, level, attribute);
        for (var timeline : level.dimensionType().timelines()) {
            // Moon phase and custom multi-day timelines continue to follow the server.
            builder.addTimelineLayer(timeline, clock -> {
                var nativeClock = level.clockManager().getInstance(clock);
                if (!timeline.is(Timelines.OVERWORLD_DAY)) return nativeClock;
                return new net.minecraft.world.clock.ClockInstance() {
                    @Override public float rate() { return settings().timeEnabled ? 0 : nativeClock.rate(); }
                    @Override public boolean isPaused() { return settings().timeEnabled || nativeClock.isPaused(); }
                    @Override public long totalTicks() { return settings().visualDayTime(nativeClock.totalTicks()); }
                    @Override public float partialTick() { return settings().timeEnabled ? 0 : nativeClock.partialTick(); }
                };
            });
        }
        if (level.canHaveWeather()) WeatherAttributes.addBuiltinLayers(builder, new WeatherAttributes.WeatherAccess() {
            @Override public float rainLevel() { return settings().rain(level.getRainLevel(samplePartialTick)); }
            @Override public float thunderLevel() { return settings().thunder(level.getThunderLevel(samplePartialTick)); }
        });
        return builder.build();
    }

    private static <T> void addActualBiomeLayer(EnvironmentAttributeSystem.Builder builder,
                                               ClientLevel level, EnvironmentAttribute<T> attribute) {
        builder.addPositionalLayer(attribute, (original, position, interpolator) -> {
            if (interpolator != null && attribute.isSpatiallyInterpolated())
                return interpolator.applyAttributeLayer(attribute, original);
            return level.getBiomeManager().getNoiseBiomeAtPosition(position.x, position.y, position.z)
                    .value().getAttributes().applyModifier(attribute, original);
        });
    }

    public static <T> T cameraAttribute(EnvironmentAttributeProbe probe, EnvironmentAttribute<T> attribute,
                                         float partialTick, SpatialAttributeInterpolator interpolator, T original) {
        if (!isVisualAttribute(attribute)) return original;
        var settings = settings();
        if (!settings.timeEnabled && !settings.weatherEnabled && !settings.ambienceEnabled) return original;
        var client = Minecraft.getInstance();
        if (client.level == null || client.gameRenderer == null) return original;
        var camera = client.gameRenderer.mainCamera();
        if (camera.attributeProbe() != probe) return original;
        configure(client);
        if (visualEnvironment == null) return original;
        samplePartialTick = partialTick;
        long gameTime = client.level.getGameTime(), dayTime = client.level.getOverworldClockTime();
        if (sampledGameTime != gameTime || sampledDayTime != dayTime) {
            sampledGameTime = gameTime; sampledDayTime = dayTime;
            visualEnvironment.invalidateTickCache();
        }
        return visualEnvironment.getValue(attribute, camera.position(), interpolator);
    }

    /** Called only from the weather, sky and fog renderers; ordinary level queries stay native. */
    public static float rain(Level level, float original) {
        return level.canHaveWeather() ? settings().rain(original) : original;
    }
    public static float thunder(Level level, float original) {
        return level.canHaveWeather() ? settings().thunder(original) : original;
    }

    /** Null means preserve the native renderer result. Never request or populate an unloaded chunk. */
    public static Biome.Precipitation precipitation(Level level, BlockPos pos) {
        var settings = settings();
        if (!settings.weatherEnabled || !level.canHaveWeather()) return null;
        if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return Biome.Precipitation.NONE;
        return switch (Objects.toString(settings.weather, "CLEAR")) {
            case "RAIN" -> Biome.Precipitation.RAIN;
            case "SNOW" -> Biome.Precipitation.SNOW;
            default -> Biome.Precipitation.NONE;
        };
    }

    /** Worker-safe immutable registry biome reference; apply only vanilla render tint resolvers. */
    public static Integer blockTint(BlockPos pos, ColorResolver resolver) {
        Biome selected = tintBiome;
        if (selected == null || !settings().ambienceEnabled) return null;
        if (resolver != BiomeColors.GRASS_COLOR_RESOLVER && resolver != BiomeColors.FOLIAGE_COLOR_RESOLVER
                && resolver != BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER && resolver != BiomeColors.WATER_COLOR_RESOLVER)
            return null;
        return resolver.getColor(selected, pos.getX(), pos.getZ());
    }

    public static boolean selectedBiomeAvailable() {
        var client = Minecraft.getInstance();
        return client.level != null && resolveBiome(client.level, settings().biome) != null;
    }

    public static void reset() {
        observedLevel = null; observed = null; visualEnvironment = null; tintBiome = null;
        sampledGameTime = sampledDayTime = Long.MIN_VALUE;
    }
}
