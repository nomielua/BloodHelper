package ru.bloodhelper.client.gui;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

final class ReGlassAtlasSourcesTest {
    private static final Identifier BUTTON = id("widget/button"), HOTBAR = id("hud/hotbar");
    private static final String DIRECTORY = "{\"type\":\"minecraft:directory\",\"source\":\"gui/sprites\",\"prefix\":\"\"}";

    @BeforeAll static void atlasCodecs() {
        var codec = net.minecraft.client.renderer.texture.atlas.SpriteSources.CODEC;
        var directory = new net.minecraft.client.renderer.texture.atlas.sources.DirectoryLister("gui/sprites", "");
        if (codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, directory).result().isEmpty())
            net.minecraft.client.renderer.texture.atlas.SpriteSources.bootstrap();
    }

    @Test void vanillaSurfacesAreFoundWithoutDecodingPixels() {
        assertEquals(Set.of(BUTTON, HOTBAR), ReGlassAtlasSources.vanillaSprites(new Packs()));
    }
    @Test void voiceChatAtlasExtensionDoesNotDisableEveryMinecraftButton() {
        var packs = new Packs();
        packs.atlas("voicechat", "{\"type\":\"minecraft:directory\",\"prefix\":\"icons/\",\"source\":\"icons\"}");
        packs.texture("voicechat", "voicechat:textures/icons/microphone.png");
        assertEquals(Set.of(BUTTON, HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }
    @Test void repeatedDefaultDirectoryFromPackStillUsesActualTextureOwner() {
        var packs = new Packs(); packs.atlas("file/pack", DIRECTORY);
        assertEquals(Set.of(BUTTON, HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }
    @Test void transparentOrCustomSpriteIsPreservedIndividually() {
        var packs = new Packs(); packs.texture("file/transparent", "minecraft:textures/gui/sprites/widget/button.png");
        assertEquals(Set.of(HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }
    @Test void atlasRemapCannotMasqueradeAsUnmodifiedButtonTexture() {
        var packs = new Packs(); packs.texture("vanilla", "minecraft:textures/gui/sprites/hud/heart/full.png");
        packs.atlas("file/custom", "{\"type\":\"minecraft:single\",\"resource\":\"minecraft:gui/sprites/hud/heart/full\",\"sprite\":\"minecraft:widget/button\"}");
        var found = ReGlassAtlasSources.vanillaSprites(packs);
        assertFalse(found.contains(BUTTON)); assertTrue(found.contains(HOTBAR));
    }
    @Test void explicitVanillaMappingAndLaterReplacementFollowAtlasOrder() {
        var packs = new Packs();
        packs.atlas("file/remove", "{\"type\":\"minecraft:filter\",\"pattern\":{\"namespace\":\"minecraft\",\"path\":\"widget/.*\"}}");
        assertEquals(Set.of(HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
        packs.atlas("file/restore", "{\"type\":\"minecraft:single\",\"resource\":\"minecraft:gui/sprites/widget/button\",\"sprite\":\"minecraft:widget/button\"}");
        assertEquals(Set.of(BUTTON, HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }
    @Test void croppedAtlasArtworkIsPreservedWithoutReadingItsImage() {
        var packs = new Packs(); packs.texture("file/custom", "minecraft:textures/custom/widgets.png");
        packs.atlas("file/custom", "{\"type\":\"minecraft:unstitch\",\"resource\":\"minecraft:custom/widgets\",\"divisor_x\":16,\"divisor_y\":16,\"regions\":[{\"sprite\":\"minecraft:widget/button\",\"x\":0,\"y\":0,\"width\":16,\"height\":16}]}");
        assertEquals(Set.of(HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }
    @Test void malformedExtensionDoesNotInvalidateEarlierValidAtlas() {
        var packs = new Packs(); packs.atlas("file/broken", "{\"type\":\"does_not_exist\"}");
        assertEquals(Set.of(BUTTON, HOTBAR), ReGlassAtlasSources.vanillaSprites(packs));
    }

    private static Identifier id(String path) { return Identifier.withDefaultNamespace(path); }
    private static final class Packs implements ResourceManager {
        private final Map<Identifier, Resource> files = new LinkedHashMap<>();
        private final List<Resource> atlases = new ArrayList<>();
        Packs() {
            atlas("vanilla", DIRECTORY);
            texture("vanilla", "minecraft:textures/gui/sprites/widget/button.png");
            texture("vanilla", "minecraft:textures/gui/sprites/hud/hotbar.png");
        }
        void atlas(String pack, String source) {
            byte[] bytes = ("{\"sources\":[" + source + "]}").getBytes(StandardCharsets.UTF_8);
            atlases.add(new Resource(null, () -> new ByteArrayInputStream(bytes)) {
                @Override public String sourcePackId() { return pack; }
            });
        }
        void texture(String pack, String path) {
            files.put(Identifier.parse(path), new Resource(null, () -> { throw new AssertionError("Atlas ownership must not decode image pixels"); }) {
                @Override public String sourcePackId() { return pack; }
            });
        }
        @Override public Set<String> getNamespaces() { return Set.of("minecraft", "voicechat"); }
        @Override public Optional<Resource> getResource(Identifier id) { return Optional.ofNullable(files.get(id)); }
        @Override public List<Resource> getResourceStack(Identifier id) { return id.equals(id("atlases/gui.json")) ? List.copyOf(atlases) : getResource(id).stream().toList(); }
        @Override public Map<Identifier, Resource> listResources(String path, Predicate<Identifier> filter) {
            var result = new LinkedHashMap<Identifier, Resource>();
            files.forEach((id, resource) -> { if (id.getPath().startsWith(path + "/") && filter.test(id)) result.put(id, resource); });
            return result;
        }
        @Override public Map<Identifier, List<Resource>> listResourceStacks(String path, Predicate<Identifier> filter) {
            var result = new LinkedHashMap<Identifier, List<Resource>>();
            listResources(path, filter).forEach((id, resource) -> result.put(id, List.of(resource))); return result;
        }
        @Override public Stream<PackResources> listPacks() { return Stream.empty(); }
    }
}
