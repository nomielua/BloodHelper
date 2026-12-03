package ru.bloodhelper.client.modules;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.jupiter.api.Assertions.*;

/** Exact bytecode contracts are checked without initializing a game or GPU. */
class WorldVisualMixinContractTest {
    @Test void fullBrightChangesAmbientLightWithoutReplacingEffectsGammaOrDarkness() throws Exception {
        String state = "net/minecraft/client/renderer/state/LightmapRenderState";
        var extract = method("net/minecraft/client/renderer/LightmapRenderStateExtractor", "extract");
        assertEquals(1, fields(extract, Opcodes.PUTFIELD, state, "ambientColor").size());
        var mixin = method("ru/bloodhelper/client/mixin/WorldVisualLightMixin", "bloodhelper$fullBright");
        assertEquals(1, fields(mixin, Opcodes.PUTFIELD, state, "ambientColor").size());
        for (var instruction : mixin.instructions) {
            if (instruction instanceof FieldInsnNode write
                    && (write.getOpcode() == Opcodes.PUTFIELD || write.getOpcode() == Opcodes.PUTSTATIC)) {
                assertEquals(state, write.owner, "FullBright may only write the extracted lightmap state");
                assertEquals("ambientColor", write.name, "Native potion strength, gamma and darkness must remain untouched");
            }
        }
        try (var shader = getClass().getClassLoader().getResourceAsStream("assets/minecraft/shaders/core/lightmap.fsh")) {
            assertNotNull(shader);
            String source = new String(shader.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(source.contains("max(lightmapInfo.AmbientColor, nightVisionColor)"));
            assertTrue(source.indexOf("max(lightmapInfo.AmbientColor, nightVisionColor)") <
                    source.indexOf("color = color - vec3(lightmapInfo.DarknessScale)"));
        }
    }
    @Test void rainHooksAreVisualQueriesAndHaveExactInvocationCounts() throws Exception {
        var columns = method("net/minecraft/client/renderer/WeatherEffectRenderer", "extractRenderState");
        var splashes = method("net/minecraft/client/multiplayer/ClientLevel", "tickWeatherEffects");
        for (var visual : List.of(columns, splashes)) {
            assertEquals(1, calls(visual, "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
            assertEquals(1, calls(visual, "net/minecraft/client/multiplayer/ClientLevel", "getPrecipitationAt").size());
        }
        assertEquals(Set.of("tickWeatherEffects"), injectionTargets("mixin/WorldVisualWeatherParticlesMixin"),
                "The particle mixin must never replace global world weather getters");
        assertEquals(1, calls(method("net/minecraft/client/renderer/SkyRenderer", "extractRenderState"),
                "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
        for (String method : List.of("getBaseColor", "updateRainFogState"))
            assertEquals(1, calls(method("net/minecraft/client/renderer/fog/environment/AtmosphericFogEnvironment", method),
                    "net/minecraft/client/multiplayer/ClientLevel", "getRainLevel").size());
        assertEquals(1, calls(method("net/minecraft/client/renderer/fog/environment/AtmosphericFogEnvironment", "getBaseColor"),
                "net/minecraft/client/multiplayer/ClientLevel", "getThunderLevel").size());
        assertEquals(Set.of("getBlockTint"), injectionTargets("mixin/WorldVisualTintMixin"),
                "Ambience may replace the visual color query, never the world's biome lookup");
    }
    @Test void noHelperOrMixinCanWriteWorldTimeWeatherBiomesLightingOrPotionEffects() throws Exception {
        var prohibited = Set.of("setDayTime", "setGameTime", "setRainLevel", "setThunderLevel", "setRaining",
                "setThundering", "setBlock", "setBlockAndUpdate", "setBiome", "addEffect", "removeEffect",
                "queueSectionData", "setLightEnabled", "setBlockLight", "setSkyLight",
                "setRate", "setPaused", "setTotalTicks");
        var checked = new LinkedHashSet<String>();
        for (String type : List.of("modules/WorldVisuals", "mixin/WorldVisualEnvironmentMixin",
                "mixin/WorldVisualWeatherMixin", "mixin/WorldVisualWeatherParticlesMixin", "mixin/WorldVisualSkyWeatherMixin", "mixin/WorldVisualFogWeatherMixin",
                "mixin/WorldVisualLightMixin", "mixin/WorldVisualTintMixin")) {
            assertReadOnlyWorldCalls("ru/bloodhelper/client/" + type, prohibited, checked);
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
    /** Include anonymous clock/weather adapters and every future nested helper, not only $1. */
    private static void assertReadOnlyWorldCalls(String type, Set<String> prohibited, Set<String> checked) throws IOException {
        if (!checked.add(type)) return;
        var node = read(type);
        for (var method : node.methods)
            for (var instruction : method.instructions)
                if (instruction instanceof MethodInsnNode call)
                    assertFalse(prohibited.contains(call.name), type + " unexpectedly calls " + call.owner + "." + call.name);
        for (var inner : node.innerClasses)
            if (inner.name.startsWith(type + "$")) assertReadOnlyWorldCalls(inner.name, prohibited, checked);
    }
    private static Set<String> injectionTargets(String type) throws IOException {
        var targets = new LinkedHashSet<String>();
        for (var method : read("ru/bloodhelper/client/" + type).methods) {
            var annotations = new ArrayList<org.objectweb.asm.tree.AnnotationNode>();
            if (method.visibleAnnotations != null) annotations.addAll(method.visibleAnnotations);
            if (method.invisibleAnnotations != null) annotations.addAll(method.invisibleAnnotations);
            for (var annotation : annotations) {
                if (annotation.values == null) continue;
                for (int i = 0; i < annotation.values.size(); i += 2) {
                    if (!"method".equals(annotation.values.get(i))) continue;
                    Object value = annotation.values.get(i + 1);
                    if (value instanceof List<?> names) for (Object name : names) targets.add((String) name);
                    else targets.add((String) value);
                }
            }
        }
        return targets;
    }
    private static List<FieldInsnNode> fields(MethodNode method, int opcode, String owner, String name) {
        var fields = new ArrayList<FieldInsnNode>();
        for (var instruction : method.instructions)
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == opcode
                    && field.owner.equals(owner) && field.name.equals(name)) fields.add(field);
        return fields;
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
