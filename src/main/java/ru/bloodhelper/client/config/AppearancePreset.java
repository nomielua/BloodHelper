package ru.bloodhelper.client.config;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Portable visual settings, deliberately separate from full profiles and personal data. */
public final class AppearancePreset {
    public static final int MAX_BYTES = 256 * 1024;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<String> GLOBAL = List.of("accent", "themeMode", "textShadow", "background",
            "hudAboveChat", "hudMenuEffects", "hideHudInPauseMenu", "hudAutoReadability", "hudDetails", "backgroundColor", "backgroundAlpha", "animations", "surfaceStyle",
            "reglassEnabled", "reglassFullGui", "reglassChatMessages", "glassBlur", "glassRefraction", "guiScale");
    public static final List<String> WIDGETS = List.of("cooldowns", "pvp", "music", "armor", "itemCounter",
            "notifications", "performance", "session", "effects", "waypoints", "sizeTimer", "watermark", "reachDisplay", "comboCounter", "saturation",
            "generalHud.widgets.fps", "generalHud.widgets.cps", "generalHud.widgets.ram", "generalHud.widgets.compass",
            "generalHud.widgets.playtime", "generalHud.widgets.days", "generalHud.widgets.keys", "generalHud.widgets.speed");
    private final JsonObject appearance;

    private AppearancePreset(JsonObject appearance) { this.appearance = appearance.deepCopy(); }
    public static AppearancePreset capture(ClientConfig config) {
        return new AppearancePreset(project(GSON.toJsonTree(config).getAsJsonObject()));
    }
    public String encode() {
        var document = new JsonObject();
        document.addProperty("format", "bloodhelper-appearance"); document.addProperty("version", 1);
        document.add("appearance", appearance.deepCopy());
        return GSON.toJson(document);
    }
    public static AppearancePreset read(Path path) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("Not a regular file");
        // Bounded even when the file grows while being read.
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new IOException("Appearance file exceeds 256 KB");
            return decode(new String(bytes, StandardCharsets.UTF_8));
        }
    }
    public static AppearancePreset decode(String json) throws IOException {
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new IOException("Appearance file too large");
        checkDepth(json);
        try {
            var root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("format") || !"bloodhelper-appearance".equals(root.get("format").getAsString())
                    || !root.has("version") || !"1".equals(root.get("version").getAsString()))
                throw new IOException("Unsupported appearance format");
            var data = root.getAsJsonObject("appearance");
            if (data == null) throw new IOException("Missing appearance");
            var result = new AppearancePreset(project(data));
            if (result.appearance.size() == 0) throw new IOException("Empty appearance");
            result.preview(new ClientConfig()); // Validate all selected fields before presenting the file.
            return result;
        } catch (RuntimeException failure) { throw new IOException("Invalid appearance file", failure); }
    }
    /** Creates an independent candidate. Neither preview nor cancellation changes live settings. */
    public ClientConfig preview(ClientConfig current) {
        JsonObject merged = GSON.toJsonTree(current).getAsJsonObject();
        merge(merged, appearance);
        ClientConfig result = GSON.fromJson(merged, ClientConfig.class);
        result.sanitize();
        return result;
    }
    private static JsonObject project(JsonObject source) {
        JsonObject result = new JsonObject();
        for (String field : GLOBAL) copy(source, result, field);
        JsonObject titles=objectAt(source,"hudTitles");
        if(titles!=null){
            if(titles.size()>256)throw new IllegalArgumentException("Too many HUD titles");
            JsonObject safe=new JsonObject();for(var entry:titles.entrySet()){
                if(entry.getKey().length()>96||!entry.getValue().isJsonPrimitive()||!entry.getValue().getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException("Invalid HUD title");
                safe.add(entry.getKey(),entry.getValue().deepCopy());}
            result.add("hudTitles",safe);
        }
        for (String widget : WIDGETS) {
            for (String field : List.of("position.x", "position.y", "position.scale", "alignment", "bottom", "background", "shadow"))
                copy(source, result, widget + "." + field);
        }
        for (String path : List.of("music.compact", "music.showCover", "music.lyricAnimation", "music.lyricColor",
                "music.lyricSize", "music.lyricGlow", "music.lyricShadow", "music.lyricDistance", "music.lyricSpread",
                "legendaryVisuals.labelScale", "legendaryVisuals.lootStyle", "legendaryVisuals.katanaColor", "legendaryVisuals.maceColor",
                "legendaryVisuals.orbitalColor", "legendaryVisuals.staffColor", "legendaryVisuals.sculkColor", "legendaryVisuals.shadowColor", "legendaryVisuals.timeBowColor",
                "legendaryVisuals.legendaryColor", "legendaryVisuals.totemColor", "legendaryVisuals.appleColor",
                "generalHud.keysStyle", "cooldowns.layout", "armor.layout", "armor.orientation", "itemCounter.layout", "itemCounter.orientation", "watermark.layout", "performance.layout"))
            copy(source, result, path);
        for (String key : List.of("armor", "itemCounter", "watermark", "performance")) {
            JsonObject parts = objectAt(source, key + ".parts");
            if (parts == null) continue;
            if (parts.size() > 256) throw new IllegalArgumentException("Too many HUD parts");
            var safe = new JsonObject();
            for (var entry : parts.entrySet()) {
                boolean valid=switch(key){case "armor"->List.of("head","chest","legs","feet").contains(entry.getKey());case "watermark"->List.of("brand","fps","ping","server","coordinates","clock","session","online").contains(entry.getKey());case "performance"->List.of("fps","ping","frame","graph").contains(entry.getKey());default->entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9/._-]{1,128}");};
                if(!valid)continue;
                var position = new JsonObject();
                for (String field : List.of("x", "y", "scale")) copy(entry.getValue().getAsJsonObject(), position, field);
                safe.add(entry.getKey(), position);
            }
            put(result, key + ".parts", safe);
        }
        JsonObject combat = objectAt(source, "combatHud.layout");
        if (combat != null) {
            if (combat.size() > CombatHudSettings.MAX_POSES) throw new IllegalArgumentException("Too many HUD positions");
            var safe = new JsonObject();
            for (var entry : combat.entrySet()) {
                if (!CombatHudSettings.validKey(entry.getKey())) continue;
                var pose = new JsonObject();
                for (String field : List.of("position.x", "position.y", "position.scale", "alignment", "bottom"))
                    copy(entry.getValue().getAsJsonObject(), pose, field);
                safe.add(entry.getKey(), pose);
            }
            put(result, "combatHud.layout", safe);
        }
        return result;
    }
    /** Normal widgets use nested config paths; combat layout stores literal HUD IDs. */
    public static JsonObject previewWidget(JsonObject config, String path, boolean combat) {
        if (combat) {
            JsonObject layout = objectAt(config, "combatHud.layout");
            String hudId = path.replace("generalHud.widgets.", "generalHud.");
            if (layout != null && layout.has(hudId) && layout.get(hudId).isJsonObject())
                return layout.getAsJsonObject(hudId);
        }
        return objectAt(config, path);
    }
    private static JsonObject objectAt(JsonObject source, String path) {
        JsonElement value = at(source, path);
        return value == null ? null : value.getAsJsonObject();
    }
    private static JsonElement at(JsonObject source, String path) {
        JsonElement current = source;
        for (String part : path.split("\\.")) {
            if (current == null) return null;
            current = current.getAsJsonObject().get(part);
        }
        return current;
    }
    private static void copy(JsonObject source, JsonObject target, String path) {
        JsonElement value = at(source, path);
        if (value == null) return;
        if (!value.isJsonPrimitive()) throw new IllegalArgumentException("Expected a visual setting");
        put(target, path, value.deepCopy());
    }
    private static void put(JsonObject target, String path, JsonElement value) {
        String[] parts = path.split("\\.");
        for (int i = 0; i < parts.length - 1; i++) {
            if (!target.has(parts[i])) target.add(parts[i], new JsonObject());
            target = target.getAsJsonObject(parts[i]);
        }
        target.add(parts[parts.length - 1], value);
    }
    private static void merge(JsonObject target, JsonObject overlay) {
        for (var entry : overlay.entrySet()) {
            if (entry.getValue().isJsonObject() && target.has(entry.getKey()) && target.get(entry.getKey()).isJsonObject())
                merge(target.getAsJsonObject(entry.getKey()), entry.getValue().getAsJsonObject());
            else target.add(entry.getKey(), entry.getValue().deepCopy());
        }
    }
    private static void checkDepth(String text) throws IOException {
        boolean quoted = false, escaped = false; int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escaped) { escaped = false; continue; }
            if (quoted && c == '\\') { escaped = true; continue; }
            if (c == '"') { quoted = !quoted; continue; }
            if (!quoted && (c == '{' || c == '[') && ++depth > 20) throw new IOException("Appearance nesting too deep");
            if (!quoted && (c == '}' || c == ']')) depth--;
        }
    }
}
