package ru.bloodhelper.client.policy;

import com.google.gson.*;
import java.util.*;

/** Immutable, bounded owner-control response. This grants no staff/server permissions. */
public record ControlSnapshot(long revision, String publicUid, boolean clientDisabled,
        Set<String> globalDisabledModules, Set<String> deviceDisabledModules,
        boolean gold, boolean purple, String nicknameColor, String minecraftUuid,
        String minecraftName, long generatedAt, ru.bloodhelper.client.cosmetic.NicknamePalette nicknameGradient) {
    public ControlSnapshot(long revision,String uid,boolean disabled,Set<String> global,Set<String> device,boolean gold,boolean purple,String color,String uuid,String name,long at){this(revision,uid,disabled,global,device,gold,purple,color,uuid,name,at,null);}
    public ControlSnapshot {
        globalDisabledModules = Set.copyOf(globalDisabledModules);
        deviceDisabledModules = Set.copyOf(deviceDisabledModules);
    }
    public static ControlSnapshot empty() {
        return new ControlSnapshot(0, "", false, Set.of(), Set.of(), false, false, null, null, null, 0);
    }
    public record Global(long revision, Set<String> disabledModules, long generatedAt, ReleaseAnnouncement announcement) {
        public Global(long revision, Set<String> modules, long at) { this(revision, modules, at, ReleaseAnnouncement.NONE); }
        public Global { disabledModules = Set.copyOf(disabledModules); Objects.requireNonNull(announcement); }
        public static Global empty() { return new Global(0, Set.of(), 0); }
        public static Global parse(JsonObject json) {
            schema(json);
            return new Global(number(json,"revision",1,Long.MAX_VALUE), modules(json,"disabledModules"),
                    number(json,"generatedAt",0,10_000_000_000L), ReleaseAnnouncement.parse(json.get("announcement")));
        }
        public JsonObject json() {
            var json = new JsonObject(); json.addProperty("schema",1); json.addProperty("revision",revision);
            json.add("disabledModules", array(disabledModules)); json.addProperty("generatedAt",generatedAt);
            json.add("announcement", announcement.json()); return json;
        }
    }
    public static ControlSnapshot parse(JsonObject json) {
        schema(json);
        long revision = number(json,"revision",1,Long.MAX_VALUE);
        String uid = string(json,"publicUid",12,false);
        if (!uid.matches("[1-9][0-9]{0,11}")) throw new IllegalArgumentException("Invalid public UID");
        Set<String> global = modules(json,"globalDisabledModules"), device = modules(json,"deviceDisabledModules");
        var union = new HashSet<>(global); union.addAll(device);
        if (!union.equals(modules(json,"disabledModules"))) throw new IllegalArgumentException("Inconsistent restrictions");
        JsonObject access = json.getAsJsonObject("earlyAccess");
        String color = string(json,"nicknameColor",7,true), uuid = string(json,"minecraftUuid",36,true), name = string(json,"minecraftName",16,true);
        if (color != null && !color.matches("#[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("Invalid color");
        if (uuid != null && !uuid.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")) throw new IllegalArgumentException("Invalid UUID");
        if (name != null && !name.matches("[A-Za-z0-9_]{1,16}")) throw new IllegalArgumentException("Invalid Minecraft name");
        return new ControlSnapshot(revision,uid,bool(json,"clientDisabled"),global,device,bool(access,"gold"),bool(access,"purple"),
                color,uuid,name,number(json,"generatedAt",0,10_000_000_000L), color==null?null:ru.bloodhelper.client.cosmetic.NicknamePalette.parse(json.get("nicknameGradient"),Integer.parseInt(color.substring(1),16)));
    }
    public JsonObject json() {
        var json = new JsonObject(); json.addProperty("schema",1); json.addProperty("revision",revision);
        json.addProperty("publicUid",publicUid); json.addProperty("clientDisabled",clientDisabled);
        json.add("globalDisabledModules",array(globalDisabledModules)); json.add("deviceDisabledModules",array(deviceDisabledModules));
        var union = new HashSet<>(globalDisabledModules); union.addAll(deviceDisabledModules); json.add("disabledModules",array(union));
        var access = new JsonObject(); access.addProperty("gold",gold); access.addProperty("purple",purple); json.add("earlyAccess",access);
        json.addProperty("nicknameColor",nicknameColor); json.addProperty("minecraftUuid",minecraftUuid); json.addProperty("minecraftName",minecraftName);
        json.add("nicknameGradient",nicknameGradient==null?JsonNull.INSTANCE:nicknameGradient.json());
        json.addProperty("generatedAt",generatedAt); return json;
    }
    private static JsonArray array(Set<String> values) { var array = new JsonArray(); values.stream().sorted().forEach(array::add); return array; }
    private static void schema(JsonObject json) { if (number(json,"schema",1,1) != 1) throw new IllegalArgumentException("Unknown control schema"); }
    private static Set<String> modules(JsonObject json,String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonArray()) throw new IllegalArgumentException("Missing modules");
        JsonArray array = json.getAsJsonArray(key);
        if (array.size() > ModulePolicy.POLICY_MODULES.size()) throw new IllegalArgumentException("Too many restrictions");
        var result = new HashSet<String>();
        for (JsonElement value : array) {
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || !ModulePolicy.POLICY_MODULES.contains(value.getAsString()) || !result.add(value.getAsString()))
                throw new IllegalArgumentException("Unknown or duplicate module");
        }
        return Set.copyOf(result);
    }
    private static boolean bool(JsonObject json,String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isBoolean()) throw new IllegalArgumentException("Invalid boolean");
        return json.get(key).getAsBoolean();
    }
    private static long number(JsonObject json,String key,long min,long max) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isNumber()
                || !json.get(key).getAsString().matches("[0-9]{1,19}")) throw new IllegalArgumentException("Invalid number");
        long result = Long.parseLong(json.get(key).getAsString());
        if (result < min || result > max) throw new IllegalArgumentException("Invalid number"); return result;
    }
    private static String string(JsonObject json,String key,int max,boolean nullable) {
        if (json == null || !json.has(key)) throw new IllegalArgumentException("Missing string");
        JsonElement value = json.get(key); if (nullable && value.isJsonNull()) return null;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().length() > max) throw new IllegalArgumentException("Invalid string");
        return value.getAsString();
    }
}
