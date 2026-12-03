package ru.bloodhelper.client.tiers;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Provider caches belong to the game thread; at most one low-priority HTTP job is in flight. */
public final class TierService {
    private static final long TTL = TimeUnit.MINUTES.toNanos(15), RETRY = TimeUnit.MINUTES.toNanos(1), INTERVAL = TimeUnit.SECONDS.toNanos(1);
    private static final int MAX_PROFILES = 512;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r,"BloodHelper tiers"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
    private record Cached(TierProfile profile, long expires, boolean known, String error) {}
    private record Candidate(String name, UUID uuid) {}
    private record Result(String source, String name, TierProfile profile, Map<String,TierProfile> dump, String error, boolean sourceFailure) {}
    private static final class ProviderState {
        final Map<String,Cached> cache = new LinkedHashMap<>();
        Map<String,TierProfile> snapshot = Map.of();
        long snapshotExpires, nextRequest;
        String status = "", lastLoggedError = "";
    }
    private static final Map<String,ProviderState> states = new HashMap<>();
    private static CompletableFuture<Result> pending;
    private static String pendingSource = "";
    private static long generation, pendingGeneration;
    private record Lookup(Object owner, String source, Candidate player) {}
    public record LookupView(TierProfile profile, boolean ready, String error) {}
    private static Lookup lookup;
    private TierService() {}
    public static void tick(Minecraft mc) {
        long now = System.nanoTime();
        if (pending != null && pending.isDone()) {
            Result result;
            try { result = pending.join(); }
            catch (RuntimeException e) { result = new Result(pendingSource,"",TierProfile.EMPTY,null,"API",true); }
            pending = null; pendingSource = "";
            if (pendingGeneration == generation) apply(result, now);
        }
        // An explicit /checktiers lookup has priority over passive nametag scans, without another HTTP worker.
        if (lookup != null && pending == null && BloodHelperClient.config().serverAllowsModule("otherTiers")) {
            var request = lookup;
            var state = states.computeIfAbsent(request.source, ignored -> new ProviderState());
            if (now >= state.nextRequest && !lookupView(request.source, request.player.name).ready()) {
                var cached = state.cache.get(request.player.name.toLowerCase(Locale.ROOT));
                if (request.source.equals("CIS")) start("CIS", TierService::fetchCis);
                else if (cached == null || cached.expires <= now) start(request.source, () -> fetch(request.source, request.player));
                state.nextRequest = now + INTERVAL;
            }
        }
        var cfg = BloodHelperClient.config().otherTiers;
        if (!cfg.enabled || (!cfg.nametags && !cfg.tab) || ru.bloodhelper.client.modules.StreamerMode.hideNametags()
                || mc.player == null || mc.level == null || mc.getConnection() == null || pending != null) return;
        String source = cfg.provider;
        ProviderState state = states.computeIfAbsent(source, ignored -> new ProviderState());
        if (now < state.nextRequest) return;
        state.nextRequest = now + INTERVAL;
        if (source.equals("CIS")) {
            if (now >= state.snapshotExpires) start(source, TierService::fetchCis);
            return;
        }
        Map<String,Candidate> players = new LinkedHashMap<>();
        var self = mc.player.getGameProfile();
        add(players, self.name(), self.id());
        mc.level.players().stream().filter(p -> p != mc.player).sorted(Comparator.comparingDouble(p -> mc.player.distanceToSqr(p))).limit(64)
                .forEach(p -> add(players, p.getGameProfile().name(), p.getGameProfile().id()));
        mc.getConnection().getOnlinePlayers().stream().limit(128).forEach(p -> add(players, p.getProfile().name(), p.getProfile().id()));
        for (var entry : players.entrySet()) {
            var value = state.cache.get(entry.getKey());
            if (value != null && value.expires > now) continue;
            start(source, () -> fetch(source, entry.getValue())); break;
        }
    }
    private static void add(Map<String,Candidate> players, String name, UUID uuid) {
        if (name != null && name.matches("[A-Za-z0-9_]{1,16}")) players.putIfAbsent(name.toLowerCase(Locale.ROOT),new Candidate(name,uuid));
    }
    public static void openLookup(Object owner, String source, String name) {
        if (!Set.of("CIS", "MC", "PVP", "A", "MY").contains(source) || !name.matches("[A-Za-z0-9_]{1,16}")) return;
        lookup = new Lookup(owner, source, new Candidate(name, null));
    }
    public static void closeLookup(Object owner) { if (lookup != null && lookup.owner == owner) lookup = null; }
    public static LookupView lookupView(String source, String name) {
        var state = states.get(source);
        if (state == null) return new LookupView(TierProfile.EMPTY, false, "");
        long now = System.nanoTime(); String key = name.toLowerCase(Locale.ROOT);
        if (source.equals("CIS") && state.snapshotExpires > now)
            return new LookupView(state.snapshot.getOrDefault(key, TierProfile.EMPTY), true, "");
        var cached = state.cache.get(key);
        if (!source.equals("CIS") && cached != null && cached.expires > now)
            return new LookupView(cached.profile, cached.known, cached.known ? "" : cached.error);
        boolean loading = pending != null && pendingSource.equals(source);
        return new LookupView(TierProfile.EMPTY, false, loading || state.status.equals("OK") ? "" : state.status);
    }
    private static void start(String source, java.util.function.Supplier<Result> fetch) {
        pendingSource = source; pendingGeneration = generation;
        pending = CompletableFuture.supplyAsync(fetch, WORKER);
    }
    private static void apply(Result result, long now) {
        var state = states.computeIfAbsent(result.source, ignored -> new ProviderState());
        state.status = result.error.isEmpty() ? "OK" : result.error;
        if (!result.error.isEmpty() && !result.error.equals(state.lastLoggedError)) {
            org.slf4j.LoggerFactory.getLogger("BloodHelper tiers").warn("{}: {}",result.source,result.error);
            state.lastLoggedError = result.error;
        } else if (result.error.isEmpty()) state.lastLoggedError = "";
        if (result.dump != null) { state.snapshot = result.dump; state.snapshotExpires = now + TTL; }
        else if (!result.name.isEmpty()) {
            String key = result.name.toLowerCase(Locale.ROOT);
            if (!state.cache.containsKey(key) && state.cache.size() >= MAX_PROFILES) state.cache.remove(state.cache.keySet().iterator().next());
            // A malformed player response backs off that player without starving later names.
            state.cache.put(key,new Cached(result.profile,now+(result.error.isEmpty()?TTL:RETRY),result.error.isEmpty(),result.error));
        }
        state.nextRequest = now + (result.sourceFailure ? RETRY : INTERVAL);
    }
    public static TierProfile.Badge badge(String name, String mode) {
        String source = BloodHelperClient.config().otherTiers.provider;
        var state = states.get(source); if (state == null || name == null) return null;
        long now = System.nanoTime(); String key = name.toLowerCase(Locale.ROOT);
        TierProfile profile;
        if (source.equals("CIS")) profile = now < state.snapshotExpires ? state.snapshot.get(key) : null;
        else { var value = state.cache.get(key); profile = value == null || value.expires < now ? null : value.profile; }
        return profile == null ? null : profile.select(mode);
    }
    public static String status(boolean ru) {
        String source = BloodHelperClient.config().otherTiers.provider; var state = states.get(source);
        if (pending != null && pendingSource.equals(source)) return ru ? "Загрузка в фоне…" : "Loading in background…";
        if (state == null || state.status.isEmpty()) return ru ? "Ожидание загрузки в мире" : "Waiting for in-world lookup";
        if (state.status.equals("OK")) {
            if (source.equals("CIS")) return (ru ? "Загружено игроков: " : "Players loaded: ") + state.snapshot.size();
            long now = System.nanoTime();
            long checked = state.cache.values().stream().filter(c -> c.known && c.expires > now).count();
            long ranked = state.cache.values().stream().filter(c -> c.known && c.expires > now && !c.profile.ranks().isEmpty()).count();
            return (ru ? "Проверено: " : "Checked: ") + checked + (ru ? " · с тирами: " : " · ranked: ") + ranked;
        }
        return (ru ? "Повтор запроса: " : "Lookup will retry: ") + state.status;
    }
    public static String selfStatus(boolean ru) {
        var mc = Minecraft.getInstance(); if (mc.player == null) return "";
        var cfg = BloodHelperClient.config().otherTiers; String name = mc.player.getGameProfile().name();
        var badge = badge(name,cfg.gamemode);
        if (badge != null) return (ru ? "Твой тир: " : "Your tier: ") + badge.tier() + " · " + badge.mode();
        var state = states.get(cfg.provider); long now = System.nanoTime(); boolean loaded = false;
        if (state != null) {
            var cached = state.cache.get(name.toLowerCase(Locale.ROOT));
            loaded = cfg.provider.equals("CIS") ? state.snapshotExpires > now : cached != null && cached.known && cached.expires > now;
        }
        return loaded ? (ru ? "Твой тир: нет данных для выбранного режима" : "Your tier: no data for this mode")
                : (ru ? "Твой тир: ещё не загружен" : "Your tier: not loaded yet");
    }
    private static Result fetch(String source, Candidate player) {
        boolean identityLookup = false;
        try {
            String endpoint;
            if (source.equals("A")) endpoint = "https://api.atiers.net/api/v1/player/" + player.name;
            else if (source.equals("MY")) endpoint = "https://mytiers.ru/api/players/" + player.name;
            else {
                String uuid;
                if (player.uuid != null && player.uuid.version() == 4) uuid = player.uuid.toString().replace("-", "");
                else {
                    identityLookup = true; JsonObject identity;
                    try { identity = get("https://api.minecraftservices.com/minecraft/profile/lookup/name/"+player.name,32*1024); }
                    catch (java.io.IOException failure) { identity = get("https://api.mojang.com/users/profiles/minecraft/"+player.name,32*1024); }
                    if (identity == null) return new Result(source,player.name,TierProfile.EMPTY,null,"",false);
                    var id = identity.get("id");
                    if (id == null || !id.getAsString().matches("[a-fA-F0-9]{32}")) throw new IllegalArgumentException("UUID");
                    uuid = id.getAsString(); identityLookup = false;
                }
                if (source.equals("MC")) uuid = uuid.substring(0,8)+"-"+uuid.substring(8,12)+"-"+uuid.substring(12,16)+"-"+uuid.substring(16,20)+"-"+uuid.substring(20);
                endpoint = (source.equals("MC") ? "https://mctiers.com/api/v2/profile/" : "https://pvptiers.com/api/profile/") + uuid;
            }
            var data = get(endpoint,512*1024);
            return new Result(source,player.name,data == null ? TierProfile.EMPTY : TierProfile.parse(source,data),null,"",false);
        } catch (Exception e) { return new Result(source,player.name,TierProfile.EMPTY,null,error(e),!identityLookup && e instanceof java.io.IOException); }
    }
    private static Result fetchCis() {
        try {
            var root = get("https://cdn.cistiers.com/api/dump.json",8*1024*1024);
            if (root == null || !root.has("data") || !root.get("data").isJsonObject()) throw new IllegalArgumentException("schema");
            var data = root.getAsJsonObject("data"); if (data.size() > 75000) throw new IllegalArgumentException("limit");
            Map<String,TierProfile> snapshot = new HashMap<>();
            for (var e : data.entrySet()) if (e.getKey().matches("[A-Za-z0-9_]{1,16}") && e.getValue().isJsonObject()) {
                var profile = TierProfile.parse("CIS",e.getValue().getAsJsonObject());
                if (!profile.ranks().isEmpty()) snapshot.put(e.getKey().toLowerCase(Locale.ROOT),profile);
            }
            return new Result("CIS","",TierProfile.EMPTY,Map.copyOf(snapshot),"",false);
        } catch (Exception e) { return new Result("CIS","",TierProfile.EMPTY,null,error(e),true); }
    }
    private static String error(Exception e) {
        String message = e.getMessage();
        if (message != null && message.matches("(?:DNS|timeout|HTTP [0-9]{3}) [a-zA-Z0-9.-]+")) return message;
        return e instanceof UnknownHostException ? "DNS" : e instanceof SocketTimeoutException ? "timeout" : "API";
    }
    private static JsonObject get(String url, int limit) throws Exception {
        throw new java.io.IOException("offline_edition");
    }
    public static void reset() {
        // Cancelling CompletableFuture does not abort HTTP. Retain the future to prevent queued stale jobs.
        generation++; states.clear(); lookup = null;
    }
}
