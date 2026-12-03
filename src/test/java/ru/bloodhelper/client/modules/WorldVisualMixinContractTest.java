package ru.bloodhelper.client.modules;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import static org.junit.jupiter.api.Assertions.*;

/** Exact bytecode contracts are checked without initializing a game or GPU. */
class WorldVisualMixinContractTest {
    @Test void fullBrightChangesTheNativeNightVisionUniformAndNotGammaOrDarkness() throws Exception {
        var method = method("net/minecraft/client/renderer/LightTexture", "updateLightTexture");
        var writes = calls(method, "com/mojang/blaze3d/buffers/Std140Builder", "putFloat");
        assertEquals(7, writes.size());
        var previous = writes.get(3).getPrevious();
        while (previous.getOpcode() < 0) previous = previous.getPrevious();
        assertInstanceOf(VarInsnNode.class, previous);
        assertEquals(Opcodes.FLOAD, previous.getOpcode());
        assertEquals(13, ((VarInsnNode)previous).var);
        try (var shader = getClass().getClassLoader().getResourceAsStream("assets/minecraft/shaders/core/lightmap.fsh")) {
            assertNotNull(shader);
            String source = new String(shader.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(source.contains("float NightVisionFactor;"));
            assertTrue(source.indexOf("float NightVisionFactor;") < source.indexOf("float DarknessScale;"));
        }
    }
    @Test void rainHooksAreRendererQueriesAndHaveExactInvocationCounts() throws Exception {
        assertEquals(1, calls(method("net/minecraft/client/renderer/WeatherEffectRenderer", "extractRenderState"),
                "net/minecraft/world/level/Level", "getRainLevel").size());
        assertEquals(1, calls(method("net/minecraft/client/renderer/WeatherEffectRenderer", "tickRainParticles"),
                "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
        assertEquals(1, calls(method("net/minecraft/client/renderer/SkyRenderer", "extractRenderState"),
                "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
        for (String method : List.of("getBaseColor", "updateRainFogState"))
            assertEquals(1, calls(method("net/minecraft/client/renderer/fog/environment/AtmosphericFogEnvironment", method),
                    "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
    }
    @Test void noHelperOrMixinCanWriteWorldTimeWeatherBiomesLightingOrPotionEffects() throws Exception {
        var prohibited = Set.of("setDayTime", "setGameTime", "setRainLevel", "setThunderLevel", "setRaining",
                "setThundering", "setBlock", "setBlockAndUpdate", "setBiome", "addEffect", "removeEffect",
                "queueSectionData", "setLightEnabled", "setBlockLight", "setSkyLight");
        for (String type : List.of("modules/WorldVisuals", "modules/WorldVisuals$1", "mixin/WorldVisualEnvironmentMixin",
                "mixin/WorldVisualWeatherMixin", "mixin/WorldVisualSkyWeatherMixin", "mixin/WorldVisualFogWeatherMixin",
                "mixin/WorldVisualLightMixin", "mixin/WorldVisualTintMixin")) {
            for (var method : read("ru/bloodhelper/client/" + type).methods)
                for (var instruction : method.instructions)
                    if (instruction instanceof MethodInsnNode call)
                        assertFalse(prohibited.contains(call.name), type + " unexpectedly calls " + call.owner + "." + call.name);
        }
    }
    @Test void paleGardenPaletteComesFromTheActualBiomeRegistryData() throws Exception {
        try (var biome = getClass().getClassLoader().getResourceAsStream("data/minecraft/worldgen/biome/pale_garden.json")) {
            assertNotNull(biome);
            String json = new String(biome.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(json.contains("minecraft:visual/fog_color"));
            assertTrue(json.contains("minecraft:visual/sky_color"));
            assertTrue(json.contains("minecraft:visual/water_fog_color"));
            assertTrue(json.contains("\"grass_color\""));
            assertTrue(json.contains("\"foliage_color\""));
        }
    }
    private static List<MethodInsnNode> calls(MethodNode method, String owner, String name) {
        var calls = new ArrayList<MethodInsnNode>();
        for (var instruction : method.instructions)
            if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) calls.add(call);
        return calls;
    }
    private static MethodNode method(String type, String name) throws IOException {
        return read(type).methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
    }
    private static ClassNode read(String type) throws IOException {
        try (var input = WorldVisualMixinContractTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            assertNotNull(input, type);
            var node = new ClassNode(); new ClassReader(input).accept(node, 0); return node;
        }
    }
}
