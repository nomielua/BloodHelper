package ru.bloodhelper.client.config;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Versioned settings for sharing. Personal content never leaves the current installation. */
public final class PortableConfigProfile {
    public static final int MAX_BYTES = 512 * 1024;
    public static final String FORMAT = "bloodhelper-config";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    // Deliberate allowlist: future account/history fields cannot accidentally become portable.
    private static final List<String> FIELDS = List.of("schemaVersion", "optimizer", "betterNameVisibility",
            "language", "accent", "themeMode", "hudEditor", "renderQuality", "textShadow", "background",
            "hudAboveChat", "hudMenuEffects", "hudAutoReadability", "inventorySearch", "screenshotAutoCopy",
            "screenshotActions", "hudDetails", "hudTitles", "backgroundColor", "backgroundAlpha", "animations", "surfaceStyle",
            "glassBlur", "glassRefraction", "guiScale", "menuKey", "cooldowns", "opponentCooldowns",
            "legendarySounds", "legendarySize", "legendaryVisuals", "resourcePack", "pvp", "music",
            "armor", "itemCounter", "notifications", "performance", "session", "effects", "deathRecap", "chatTools",
            "abilityGuide", "quickCommands", "waypoints", "sizeTimer", "streamer", "zoom", "deathScreenshot",
            "chatMentions", "cooldownReady", "combatTimeline", "combatHud", "musicDucking", "dropGuard",
            "slotLocks", "shulkerPreview", "chatDrafts", "coordinateLinks", "backgroundAlerts", "discordPresence",
            "crosshair", "watermark", "aspectRatio", "motionBlur", "inventoryProfiles", "inventoryUi", "skins");
    private static final List<String> LOCAL = List.of("voice", "serverSafeMode", "aiAssistant", "waypoints.entries", "music.preferredSource",
            "music.lyricAdjustments", "quickCommands.slots", "quickCommands.slotsVersion", "discordPresence.customText");
    private final String name;
    private final JsonObject settings;

    private PortableConfigProfile(String name, JsonObject settings) {
        this.name = validName(name);
        this.settings = project(settings);
    }
    public String name() { return name; }
    public PortableConfigProfile named(String name) { return new PortableConfigProfile(name, settings); }
    public static PortableConfigProfile capture(String name, ClientConfig config) {
        return new PortableConfigProfile(name, GSON.toJsonTree(config).getAsJsonObject());
    }
    public String encode() {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT); root.addProperty("version", 1); root.addProperty("name", name);
        root.add("settings", settings.deepCopy());
        return GSON.toJson(root);
    }
    public static PortableConfigProfile read(Path path) throws IOException { return decode(readText(path)); }
    /** Local profiles from older BloodHelper versions remain selectable and exportable. */
    static PortableConfigProfile readStored(Path path, String name) throws IOException {
        String text = readText(path);
        try {
            JsonObject root = parse(text);
            if (root.has("format")) return decode(text).named(name);
            if (!root.has("schemaVersion")) throw new IOException("Unknown local profile format");
            return validated(name, root);
        } catch (RuntimeException error) { throw new IOException("Invalid profile", error); }
    }
    public static PortableConfigProfile decode(String text) throws IOException {
        try {
            JsonObject root = parse(text);
            if (!root.has("format") || !FORMAT.equals(root.get("format").getAsString())
                    || !root.has("version") || !"1".equals(root.get("version").getAsString()))
                throw new IOException("Unsupported config format or version");
            if (!root.has("name") || !root.has("settings") || !root.get("settings").isJsonObject())
                throw new IOException("Missing profile name or settings");
            return validated(root.get("name").getAsString(), root.getAsJsonObject("settings"));
        } catch (RuntimeException error) { throw new IOException("Invalid config file", error); }
    }
    private static PortableConfigProfile validated(String name, JsonObject data) throws IOException {
        validate(project(data), ClientConfig.class);
        if (data.has("schemaVersion") && data.get("schemaVersion").getAsInt() > new ClientConfig().schemaVersion)
            throw new IOException("Config needs a newer BloodHelper version");
        PortableConfigProfile profile = new PortableConfigProfile(name, data);
        if (profile.settings.size() == 0) throw new IOException("Empty config");
        ClientConfig candidate = profile.preview(new ClientConfig());
        return capture(name, candidate); // Normalise/clamp before this profile can enter the library.
    }
    public ClientConfig preview(ClientConfig local) {
        JsonObject target = GSON.toJsonTree(new ClientConfig()).getAsJsonObject();
        for (var entry : settings.entrySet()) target.add(entry.getKey(), entry.getValue().deepCopy());
        JsonObject personal = GSON.toJsonTree(local).getAsJsonObject();
        for (String path : LOCAL) {
            JsonElement value = at(personal, path);
            if (value != null) put(target, path, value.deepCopy());
        }
        ClientConfig candidate = GSON.fromJson(target, ClientConfig.class);
        candidate.sanitize();
        return candidate;
    }
    public static String validName(String name) {
        if (name == null || !name.matches("[\\p{L}\\p{N}_ -]{1,40}") || name.isBlank())
            throw new IllegalArgumentException("Use 1–40 letters, digits, spaces, _ or -");
        String clean = name.strip();
        if (clean.toUpperCase(Locale.ROOT).matches("CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9]"))
            throw new IllegalArgumentException("Reserved file name");
        return clean;
    }
    /** Gson accepts coercions such as strings for booleans; shared files must keep real JSON types. */
    private static void validate(JsonElement value, java.lang.reflect.Type type) {
        if (value == null || value.isJsonNull()) throw new IllegalArgumentException("Null setting");
        if (type instanceof java.lang.reflect.ParameterizedType parameterized) {
            Class<?> raw = (Class<?>) parameterized.getRawType();
            if (java.util.Map.class.isAssignableFrom(raw)) {
                if (!value.isJsonObject() || value.getAsJsonObject().size() > 4096) throw new IllegalArgumentException("Invalid map");
                for (var entry : value.getAsJsonObject().entrySet()) validate(entry.getValue(), parameterized.getActualTypeArguments()[1]);
                return;
            }
            if (java.util.Collection.class.isAssignableFrom(raw)) {
                if (!value.isJsonArray() || value.getAsJsonArray().size() > 4096) throw new IllegalArgumentException("Invalid list");
                for (JsonElement entry : value.getAsJsonArray()) validate(entry, parameterized.getActualTypeArguments()[0]);
                return;
            }
        }
        if (!(type instanceof Class<?> cls)) throw new IllegalArgumentException("Unknown setting type");
        if (cls.isArray()) {
            if (!value.isJsonArray() || value.getAsJsonArray().size() > 4096) throw new IllegalArgumentException("Invalid array");
            for (JsonElement entry : value.getAsJsonArray()) validate(entry, cls.getComponentType());
        } else if (cls == String.class) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("Expected text");
        } else if (cls == boolean.class || cls == Boolean.class) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException("Expected boolean");
        } else if (cls.isPrimitive() || Number.class.isAssignableFrom(cls)) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || !Double.isFinite(value.getAsDouble()))
                throw new IllegalArgumentException("Expected finite number");
            if (cls == int.class || cls == Integer.class) value.getAsBigDecimal().intValueExact();
            if (cls == long.class || cls == Long.class) value.getAsBigDecimal().longValueExact();
        } else {
            if (!value.isJsonObject()) throw new IllegalArgumentException("Expected settings object");
            JsonObject object = value.getAsJsonObject();
            for (var field : cls.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) || !object.has(field.getName())) continue;
                validate(object.get(field.getName()), field.getGenericType());
            }
        }
    }
    private static JsonObject project(JsonObject source) {
        JsonObject result = new JsonObject();
        for (String field : FIELDS) if (source.has(field)) result.add(field, source.get(field).deepCopy());
        for (String path : LOCAL) remove(result, path);
        return result;
    }
    private static JsonElement at(JsonObject root, String path) {
        JsonElement current = root;
        for (String key : path.split("\\.")) {
            if (current == null || !current.isJsonObject()) return null;
            current = current.getAsJsonObject().get(key);
        }
        return current;
    }
    private static void put(JsonObject root, String path, JsonElement value) {
        String[] keys = path.split("\\.");
        for (int i = 0; i < keys.length - 1; i++) {
            if (!root.has(keys[i]) || !root.get(keys[i]).isJsonObject()) root.add(keys[i], new JsonObject());
            root = root.getAsJsonObject(keys[i]);
        }
        root.add(keys[keys.length - 1], value);
    }
    private static void remove(JsonObject root, String path) {
        String[] keys = path.split("\\.");
        for (int i = 0; i < keys.length - 1; i++) {
            if (!root.has(keys[i]) || !root.get(keys[i]).isJsonObject()) return;
            root = root.getAsJsonObject(keys[i]);
        }
        root.remove(keys[keys.length - 1]);
    }
    private static String readText(Path path) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("Not a regular file");
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new IOException("Config exceeds 512 KB");
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
    private static JsonObject parse(String text) throws IOException {
        if (text == null || text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IOException("Config exceeds 512 KB");
        boolean quoted = false, escaped = false; int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escaped) { escaped = false; continue; }
            if (quoted && c == '\\') { escaped = true; continue; }
            if (c == '"') { quoted = !quoted; continue; }
            if (!quoted && (c == '{' || c == '[') && ++depth > 24) throw new IOException("Config nesting too deep");
            if (!quoted && (c == '}' || c == ']')) depth--;
        }
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
