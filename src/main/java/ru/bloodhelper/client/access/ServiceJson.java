package ru.bloodhelper.client.access;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class ServiceJson {
    private ServiceJson() {}
    static JsonObject object(byte[] bytes) throws IOException {
        int depth=0;boolean quoted=false,escaped=false;
        for(byte character:bytes) {
            if(quoted) {if(escaped)escaped=false;else if(character=='\\')escaped=true;else if(character=='"')quoted=false;continue;}
            if(character=='"')quoted=true;
            else if(character=='{'||character=='['){if(++depth>24)throw new IOException("Service JSON nested too deeply");}
            else if(character=='}'||character==']'){if(--depth<0)throw new IOException("Invalid service JSON");}
        }
        if(quoted||depth!=0)throw new IOException("Invalid service JSON");
        try {
            var root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) throw new IOException("Invalid service response");
            return root.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException bad) { throw new IOException("Invalid service response", bad); }
    }
    static String string(JsonObject root, String name, int limit) throws IOException {
        JsonElement value = root.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException("Missing field: " + name);
        String result = value.getAsString();
        if (result.length() > limit) throw new IOException("Oversized field: " + name);
        return result;
    }
    static long number(JsonObject root, String name) throws IOException {
        JsonElement value = root.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
                || !value.getAsString().matches("-?[0-9]{1,18}")) throw new IOException("Invalid number: " + name);
        try { return Long.parseLong(value.getAsString()); }
        catch (NumberFormatException bad) { throw new IOException("Invalid number: " + name); }
    }
    static boolean bool(JsonObject root, String name) throws IOException {
        JsonElement value = root.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
            throw new IOException("Invalid boolean: " + name);
        return value.getAsBoolean();
    }
    /** Display identifier only. Authentication always retains the separate legacy wire UID. */
    static String publicUid(JsonObject root) throws IOException {
        if (root.has("publicUid")) {
            String value = string(root, "publicUid", 12);
            if (!value.matches("[1-9][0-9]{0,11}")) throw new IOException("Invalid public UID");
            return value;
        }
        // Compatibility with an older service, never a guessed value before registration.
        String value = uid(root).substring(3).replaceFirst("^0+", "");
        if (!value.matches("[1-9][0-9]{0,11}")) throw new IOException("Invalid legacy display UID");
        return value;
    }
    static String uid(JsonObject root) throws IOException {
        String uid = string(root, "uid", 32);
        if (!uid.matches("BH-[0-9]{6,20}")) throw new IOException("Invalid UID");
        return uid;
    }
}
