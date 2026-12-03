package ru.bloodhelper.client.gui;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.client.renderer.texture.atlas.sources.DirectoryLister;
import net.minecraft.client.renderer.texture.atlas.sources.SingleFile;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** Resolves GUI sprite ownership once per reload, without loading any image pixels. */
final class ReGlassAtlasSources {
    private static final Identifier ATLAS = Identifier.withDefaultNamespace("atlases/gui.json");
    private ReGlassAtlasSources() {}

    static Set<Identifier> vanillaSprites(ResourceManager resources) {
        Map<Identifier, Boolean> sprites = new HashMap<>();
        for (Resource atlas : resources.getResourceStack(ATLAS)) {
            try (var reader = atlas.openAsReader()) {
                // Atlas files are additive. Voice chat, for example, adds icons/ without
                // changing widget/button. Checking only the last file's pack rejects both.
                var sources = SpriteSources.FILE_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                for (SpriteSource source : sources) source.run(resources, new SpriteSource.Output() {
                    @Override public void add(Identifier id, Resource resource) {
                        sprites.put(id, directGuiTexture(source, id) && "vanilla".equals(resource.sourcePackId()));
                    }
                    @Override public void add(Identifier id, SpriteSource.DiscardableLoader loader) {
                        // Cropped/recoloured/generated artwork is not a vanilla surface.
                        sprites.put(id, false);
                        loader.discard();
                    }
                    @Override public void removeAll(Predicate<Identifier> filter) {
                        sprites.keySet().removeIf(filter);
                    }
                });
            } catch (IOException | RuntimeException ignored) {
                // Minecraft skips an invalid atlas definition too. Keep prior valid sources.
            }
        }
        return sprites.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
    }

    private static boolean directGuiTexture(SpriteSource source, Identifier sprite) {
        if (!"minecraft".equals(sprite.getNamespace())) return false;
        if (source instanceof DirectoryLister directory)
            return directory.sourcePath().equals("gui/sprites") && directory.idPrefix().isEmpty();
        return source instanceof SingleFile file && file.resourceId().equals(
                Identifier.withDefaultNamespace("gui/sprites/" + sprite.getPath()));
    }
}
