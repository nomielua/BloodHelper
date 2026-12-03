package ru.bloodhelper.client.gui;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import ru.bloodhelper.client.BloodHelperClient;

/** Component names in the client's chosen UI language, without changing Minecraft's language. */
public final class UiLanguage {
    private static final Pattern NUMBER_FORMAT = Pattern.compile("%(\\d+\\$)?[\\d.]*[df]");
    private static final Pattern ARGUMENT = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");
    private record Tables(ResourceManager manager, Map<String, String> english, Map<String, String> russian) {}
    private static volatile Tables cached = new Tables(null, Map.of(), Map.of());
    private static boolean registered;

    private UiLanguage() {}

    /** Register during client initialization, before the first resource reload. */
    public static synchronized void register() {
        if (registered) return;
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath("bloodhelper", "ui_languages"),
                (ResourceManagerReloadListener) UiLanguage::reload);
        registered = true;
    }

    /** Opaque identity for derived labels; changes even when the same resource manager reloads. */
    public static Object cacheToken() { return tables(); }

    public static String text(Component component) {
        if (component == null) return "";
        Tables tables = tables();
        boolean russian = "ru".equals(BloodHelperClient.config().language);
        return resolve(component, russian ? tables.russian : tables.english, tables.english, 0);
    }

    private static Tables tables() {
        Minecraft client = Minecraft.getInstance();
        ResourceManager manager = client == null ? null : client.getResourceManager();
        Tables current = cached;
        if (manager != null && current.manager != manager) {
            reload(manager);
            current = cached;
        }
        return current;
    }

    private static synchronized void reload(ResourceManager manager) {
        Map<String, String> english = load(manager, "en_us");
        Map<String, String> russian = load(manager, "ru_ru");
        // An early call before packs are available must not permanently cache an empty language.
        Tables next = new Tables(english.isEmpty() && russian.isEmpty() ? null : manager, english, russian);
        // Sprite ownership is resource work. Complete it during reload instead of first opening an inventory.
        ReGlassResources.prepare(manager, next);
        cached = next;
    }

    private static Map<String, String> load(ResourceManager manager, String language) {
        Map<String, String> entries = new HashMap<>();
        if (manager == null) return Map.of();
        List<String> namespaces = manager.getNamespaces().stream().sorted().toList();
        for (String namespace : namespaces) {
            Identifier path = Identifier.fromNamespaceAndPath(namespace, "lang/" + language + ".json");
            // Resource stacks run from the base pack to the highest-priority override.
            for (var resource : manager.getResourceStack(path)) {
                try (var reader = resource.openAsReader()) {
                    var root = JsonParser.parseReader(reader);
                    if (!root.isJsonObject()) continue;
                    for (var entry : root.getAsJsonObject().entrySet()) {
                        if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isString())
                            entries.put(entry.getKey(), entry.getValue().getAsString());
                    }
                } catch (IOException | RuntimeException ignored) {
                    // A malformed optional pack must not prevent names or the rest of the HUD rendering.
                }
            }
        }
        return Map.copyOf(entries);
    }

    /** Kept independent of game state so nested names and placeholders can be checked directly. */
    static String resolve(Component component, Map<String, String> selected, Map<String, String> fallback, int depth) {
        if (component == null || depth > 64) return "";
        StringBuilder result = new StringBuilder();
        var contents = component.getContents();
        if (contents instanceof PlainTextContents literal) {
            result.append(literal.text());
        } else if (contents instanceof TranslatableContents translated) {
            String template = selected.get(translated.getKey());
            if (template == null) template = fallback.get(translated.getKey());
            if (template == null) template = translated.getFallback();
            if (template == null) {
                // Unknown mod/server keys retain Minecraft's normal handling and fallback.
                result.append(component.plainCopy().getString());
            } else {
                Object[] arguments = translated.getArgs();
                String[] values = new String[arguments.length];
                for (int i = 0; i < arguments.length; i++)
                    values[i] = arguments[i] instanceof Component child
                            ? resolve(child, selected, fallback, depth + 1) : String.valueOf(arguments[i]);
                result.append(format(template, values));
            }
        } else {
            // Keybinds, selectors and other non-translation content are left untouched.
            result.append(component.plainCopy().getString());
        }
        for (Component sibling : component.getSiblings())
            result.append(resolve(sibling, selected, fallback, depth + 1));
        return result.toString();
    }

    private static String format(String source, String[] arguments) {
        String template = NUMBER_FORMAT.matcher(source).replaceAll("%$1s");
        var matcher = ARGUMENT.matcher(template);
        StringBuilder result = new StringBuilder();
        int cursor = 0, sequentialIndex = 0;
        while (matcher.find()) {
            result.append(template, cursor, matcher.start());
            String type = matcher.group(2);
            if ("%".equals(type) && matcher.group(1) == null) {
                result.append('%');
            } else if ("s".equals(type)) {
                int index;
                try { index = matcher.group(1) == null ? sequentialIndex++ : Integer.parseInt(matcher.group(1)) - 1; }
                catch (NumberFormatException ignored) { return source; }
                if (index < 0 || index >= arguments.length) return source;
                result.append(arguments[index]);
            } else return source;
            cursor = matcher.end();
        }
        return result.append(template, cursor, template.length()).toString();
    }
}
