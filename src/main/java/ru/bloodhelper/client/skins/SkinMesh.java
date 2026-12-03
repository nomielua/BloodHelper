package ru.bloodhelper.client.skins;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Bounded, textured cosmetic meshes. XYZ, normal XYZ and UV are stored per vertex. */
public record SkinMesh(Bone[] bones, String[] textures) {
    private static final Map<String, Optional<SkinMesh>> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> CHARACTERS = Set.of("RUDY", "VERITI", "JENNY", "MIMI_TYPH");

    public record Surface(int material, float[] vertices) {}
    public record Bone(float x, float y, float z, Surface[] surfaces) {}

    public static SkinMesh get(String character) {
        if (CustomModels.validId(character)) return CustomModels.get(character);
        if (!CHARACTERS.contains(character == null ? "" : character)) return null;
        return CACHE.computeIfAbsent(character, SkinMesh::load).orElse(null);
    }

    private static Optional<SkinMesh> load(String character) {
        String path = "/assets/bloodhelper/skins/" + character.toLowerCase(Locale.ROOT) + ".bhs";
        try (var stream = SkinMesh.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing " + path);
            try (var in = new DataInputStream(new BufferedInputStream(stream))) {
                if (in.readInt() != 0x42485332) throw new IOException("Invalid skin mesh header");
                int materialCount = in.readInt();
                if (materialCount < 1 || materialCount > 4) throw new IOException("Invalid material count");
                String[] textures = new String[materialCount];
                for (int i = 0; i < materialCount; i++) {
                    textures[i] = in.readUTF();
                    if (!textures[i].matches("textures/skins/[a-z_]{1,32}\\.png"))
                        throw new IOException("Invalid skin texture path");
                }
                if (in.readInt() != 6) throw new IOException("Invalid skin bone count");
                Bone[] bones = new Bone[6];
                int total = 0;
                for (int b = 0; b < bones.length; b++) {
                    float x = finite(in.readFloat()), y = finite(in.readFloat()), z = finite(in.readFloat());
                    int surfaceCount = in.readInt();
                    if (surfaceCount < 0 || surfaceCount > 4) throw new IOException("Invalid skin surface count");
                    Surface[] surfaces = new Surface[surfaceCount];
                    for (int s = 0; s < surfaceCount; s++) {
                        int material = in.readInt(), count = in.readInt();
                        if (material < 0 || material >= materialCount || count < 0 || count % 4 != 0
                                || count > 100_000 || (total += count) > 150_000)
                            throw new IOException("Invalid skin surface");
                        float[] vertices = new float[count * 8];
                        for (int i = 0; i < vertices.length; i++) vertices[i] = finite(in.readFloat());
                        surfaces[s] = new Surface(material, vertices);
                    }
                    bones[b] = new Bone(x, y, z, surfaces);
                }
                if (in.read() != -1) throw new IOException("Unexpected skin mesh data");
                return Optional.of(new SkinMesh(bones, textures));
            }
        } catch (IOException error) {
            org.slf4j.LoggerFactory.getLogger("BloodHelper/Skins").warn("Cannot load cosmetic {}", character, error);
            return Optional.empty();
        }
    }

    private static float finite(float value) throws IOException {
        if (!Float.isFinite(value) || Math.abs(value) > 8) throw new IOException("Invalid skin vertex");
        return value;
    }
}
