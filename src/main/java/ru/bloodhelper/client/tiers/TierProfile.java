package ru.bloodhelper.client.tiers;

import com.google.gson.*;
import java.util.*;

/** Provider wire formats are normalized without inventing ranks for missing or retired entries. */
public record TierProfile(Map<String, String> ranks) {
    public static final TierProfile EMPTY = new TierProfile(Map.of());
    public TierProfile { ranks = Map.copyOf(ranks); }
    public record Badge(String mode, String tier) {}
    public Badge select(String mode) {
        if (!"BEST".equals(mode)) { String tier = ranks.get(mode); return tier == null ? null : new Badge(mode, tier); }
        return ranks.entrySet().stream().sorted(Comparator.<Map.Entry<String,String>>comparingInt(e -> order(e.getValue())).thenComparing(Map.Entry::getKey))
                .map(e -> new Badge(e.getKey(), e.getValue())).findFirst().orElse(null);
    }
    public static int order(String tier) { return (tier.charAt(2) - '1') * 2 + (tier.charAt(0) == 'H' ? 0 : 1); }
    public static String mode(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "crystal" -> "vanilla";
            case "dpot" -> "pot";
            case "netherite", "neth_pot", "netherpot", "npot" -> "nethpot";
            case "op", "nethop", "neth_op" -> "netherop";
            default -> value.toLowerCase(Locale.ROOT);
        };
    }
    private static void add(Map<String,String> ranks, String key, String value) {
        if (value == null || key == null || !key.matches("[a-zA-Z_]{1,24}")) return;
        String tier = value.toUpperCase(Locale.ROOT);
        if (tier.matches("[HL]T[1-5]")) ranks.put(mode(key), tier);
    }
    public static TierProfile parse(String provider, JsonObject root) {
        if (flag(root,"is_restricted") || flag(root,"_fullyRestricted") || flag(root,"banned") || flag(root,"restricted")) return EMPTY;
        Map<String,String> ranks = new LinkedHashMap<>();
        if (provider.equals("MY")) {
            for (var e : root.entrySet()) {
                if (!e.getKey().endsWith("Tiers") || e.getKey().endsWith("PeakTiers") || !e.getValue().isJsonArray()) continue;
                for (var tier : e.getValue().getAsJsonArray()) if (tier.isJsonPrimitive() && tier.getAsJsonPrimitive().isString()) {
                    String key = e.getKey().substring(0,e.getKey().length()-5), value = tier.getAsString().toUpperCase(Locale.ROOT);
                    if (value.matches("[HL]T[1-5]")) { add(ranks,key,value); break; }
                }
            }
        } else if (provider.equals("CIS") || provider.equals("A")) {
            JsonElement node = root.get(provider.equals("CIS") ? "tiers" : "ranks");
            if (node != null && node.isJsonObject()) for (var e : node.getAsJsonObject().entrySet())
                if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isString()) add(ranks,e.getKey(),e.getValue().getAsString());
        } else {
            JsonElement node = root.get("rankings");
            if (node != null && node.isJsonObject()) for (var e : node.getAsJsonObject().entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                var rank = e.getValue().getAsJsonObject(); if (flag(rank,"retired")) continue;
                int tier = integer(rank,"tier",-1), pos = integer(rank,"pos",-1);
                if (tier >= 1 && tier <= 5 && (pos == 0 || pos == 1)) add(ranks,e.getKey(),(pos == 0 ? "HT" : "LT")+tier);
            }
        }
        return new TierProfile(ranks);
    }
    private static int integer(JsonObject o, String key, int fallback) {
        var v = o.get(key); if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber() || !v.getAsString().matches("[0-9]")) return fallback;
        return v.getAsInt();
    }
    private static boolean flag(JsonObject o, String key) {
        var v = o.get(key); return v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean() && v.getAsBoolean();
    }
}
