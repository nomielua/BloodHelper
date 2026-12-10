package ru.bloodhelper.client.lyrics;

import com.google.gson.*;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.music.MediaSnapshot;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Public lyric-provider lookups send track metadata only, while lyrics are enabled. */
public final class LyricsService implements AutoCloseable {
    public enum Status { DISABLED, LOADING, READY, NOT_FOUND, ERROR }
    public enum Issue { NONE, NO_MATCH, UNSYNCED, INSTRUMENTAL, MISSING_METADATA, RATE_LIMITED, NETWORK, HTTP_ERROR, INVALID_RESPONSE }
    public record ActiveLine(int index, LyricLine line, long endMs) {}
    public record Variant(String id, String album, double durationSeconds, long firstCueMs) {}
    private record Found(List<LyricLine> lines, String source, String id, String album, double duration, Issue issue, List<LyricLine> plain) {
        Found(List<LyricLine> lines, String source, String id, String album, double duration, Issue issue) {
            this(lines, source, id, album, duration, issue, List.of());
        }
        boolean hasText() { return !lines.isEmpty() || !plain.isEmpty(); }
        static Found empty(String source, Issue issue) { return new Found(List.of(), source, "", "", 0, issue); }
    }
    private record Lyrics(Found found, Status status, long lookupMs) {
        static Lyrics empty(Status status) { return new Lyrics(Found.empty("", Issue.NONE), status, 0); }
    }
    private static final int MAX_BODY = 1_048_576;
    private static final double MAX_DURATION_DIFFERENCE_SECONDS = 2;
    private final HttpClient http;
    private final Map<String, Lyrics> cache = new LinkedHashMap<>(64, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Lyrics> eldest) { return size() > 64; }
    };
    private final Set<CompletableFuture<?>> requests = new HashSet<>();
    private volatile Lyrics active = Lyrics.empty(Status.DISABLED);
    private volatile List<Found> alternatives = List.of();
    private volatile boolean alternativesLoading;
    private volatile Issue alternativesIssue = Issue.NONE;
    private volatile String trackKey = "", identity = "";
    private String title = "", artist = "";
    private volatile boolean closed;
    private volatile long trackDurationMs;
    private long generation;

    public LyricsService() {
        http = null;
    }
    LyricsService(HttpClient http) { this.http = Objects.requireNonNull(http); }

    /** Called from the client tick; never blocks the render thread. */
    public synchronized void update(MediaSnapshot snapshot, ClientConfig.MusicSettings settings) {
        update(snapshot, settings, false);
    }
    /** The expanded player may request lyrics without changing the Island's visibility preference. */
    public synchronized void update(MediaSnapshot snapshot, ClientConfig.MusicSettings settings, boolean playerOpen) {
        boolean enabled = !closed && (playerOpen || settings.enabled && !"OFF".equals(settings.lyricsMode))
                && snapshot != null && snapshot.available() && !snapshot.title().isBlank();
        if (!enabled) { if (!trackKey.isEmpty() || status() != Status.DISABLED) reset(); return; }
        var local = ru.bloodhelper.client.music.LocalMusicLyrics.forTrack(snapshot.trackToken());
        if (local != null) {
            String key = "LOCAL\u0000" + local.track();
            if (!key.equals(trackKey)) {
                reset(); trackKey = key; identity = key; title = snapshot.title(); artist = "";
                var found = new Found(local.lines(), "LOCAL", local.track(), "", snapshot.durationMs() / 1000.,
                        local.lines().isEmpty() ? Issue.NO_MATCH : Issue.NONE);
                active = new Lyrics(found, local.lines().isEmpty() ? Status.NOT_FOUND : Status.READY, 0);
            }
            trackDurationMs = snapshot.durationMs();
            return;
        }
        if (http == null) {
            if (!trackKey.isEmpty() || status() != Status.DISABLED) reset();
            return;
        }
        String nextTitle = metadata(snapshot.title()), nextArtist = metadata(snapshot.artist());
        String nextIdentity = identity(nextTitle, nextArtist, snapshot.durationMs());
        String key = nextIdentity + "\u0000" + settings.lyricsSource + "\u0000" + settings.lyricAdjustments.preferredRecord(nextIdentity);
        if (key.equals(trackKey)) { trackDurationMs = snapshot.durationMs(); return; }
        reset();
        trackKey = key; identity = nextIdentity; title = nextTitle; artist = nextArtist;
        trackDurationMs = snapshot.durationMs();
        Lyrics cached = cache.get(key);
        if (cached != null) { active = cached; remember(cached.found()); return; }
        active = Lyrics.empty(Status.LOADING);
        long token = generation, started = System.nanoTime();
        String preferred = settings.lyricAdjustments.preferredRecord(identity);
        fetchSources(title, artist, trackDurationMs, token, settings.lyricsSource, preferred).whenComplete((found, failure) -> {
            synchronized (this) {
                if (closed || token != generation || !key.equals(trackKey)) return;
                if (failure != null) found = failed(settings.lyricsSource, failure);
                Status state = found.hasText() ? Status.READY : isError(found.issue()) ? Status.ERROR : Status.NOT_FOUND;
                active = new Lyrics(found, state, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                if (state != Status.ERROR) cache.put(key, active);
                remember(found);
                cancelRequests();
            }
        });
    }
    public boolean hasSyncedLyrics() { return !active.found().lines().isEmpty(); }
    public List<LyricLine> displayLines() { var found = active.found(); return found.lines().isEmpty() ? found.plain() : found.lines(); }
    public String source() { return active.found().source(); }
    public String recordId() { return active.found().id(); }
    public Issue issue() { return active.found().issue(); }
    public long lookupMs() { return active.lookupMs(); }
    public long firstCueMs() { return firstCue(active.found().lines()); }
    public synchronized void retry() { cache.remove(trackKey); reset(); }
    public String preferredRecord(ClientConfig.MusicSettings settings) { return settings.lyricAdjustments.preferredRecord(identity); }
    public synchronized void useAutomaticRecord(ClientConfig.MusicSettings settings) {
        settings.lyricAdjustments.records.remove(identity);
        cache.remove(identity + "\u0000" + settings.lyricsSource + "\u0000");
        retry();
    }
    public String trackKey() { return trackKey; }
    public Status status() { return active.status(); }
    public boolean alternativesLoading() { return alternativesLoading; }
    public Issue alternativesIssue() { return alternativesIssue; }
    public List<Variant> variants() { return alternatives.stream().map(f -> new Variant(f.id(), f.album(), f.duration(), firstCue(f.lines()))).toList(); }

    /** Source/record-specific adjustment; switching songs, versions or providers never inherits it. */
    public int trackOffsetMs(ClientConfig.MusicSettings settings) { return settings.lyricAdjustments.offset(adjustmentKey()); }
    public int offsetMs(ClientConfig.MusicSettings settings) { return settings.lyricOffsetMs + trackOffsetMs(settings); }
    public synchronized void setTrackOffsetMs(ClientConfig.MusicSettings settings, int value) {
        if (status() == Status.READY && hasSyncedLyrics()) settings.lyricAdjustments.setOffset(adjustmentKey(), value);
    }
    public synchronized void alignFirstLineNow(ClientConfig.MusicSettings settings, long playbackMs) {
        long first = firstCueMs();
        if (status() == Status.READY && hasSyncedLyrics())
            setTrackOffsetMs(settings, (int) Math.clamp(first - playbackMs - settings.lyricOffsetMs, -30_000, 30_000));
    }
    private String adjustmentKey() { return identity + "\u0000" + source() + "\u0000" + recordId(); }

    /** Fetch alternatives only on request: a normal song change does not wait for search. */
    public synchronized void findAlternatives() {
        if (closed || http == null || trackKey.isEmpty() || alternativesLoading || status() == Status.LOADING) return;
        if (artist.isBlank() || trackDurationMs <= 0) { alternativesIssue = Issue.MISSING_METADATA; return; }
        alternativesLoading = true; alternativesIssue = Issue.NONE;
        long token = generation;
        String expectedTitle = title, expectedArtist = artist;
        long duration = trackDurationMs;
        search(expectedTitle, expectedArtist, duration, token, true).whenComplete((result, failure) -> {
            synchronized (this) {
                if (token != generation || closed) return;
                alternativesLoading = false;
                if (failure != null) { alternativesIssue = failed("LRCLIB", failure).issue(); return; }
                for (Found found : result) remember(found);
                if (result.isEmpty()) alternativesIssue = Issue.NO_MATCH;
            }
        });
    }
    public synchronized void selectVariant(String id, ClientConfig.MusicSettings settings) {
        for (Found found : alternatives) if (found.id().equals(id)) {
            active = new Lyrics(found, Status.READY, active.lookupMs());
            settings.lyricAdjustments.preferRecord(identity, id);
            trackKey = identity + "\u0000" + settings.lyricsSource + "\u0000" + id;
            cache.put(trackKey, active);
            return;
        }
    }
    private void remember(Found found) {
        if (!"LRCLIB".equals(found.source()) || found.id().isEmpty() || found.lines().isEmpty()) return;
        List<Found> values = new ArrayList<>(alternatives);
        if (values.stream().noneMatch(f -> f.id().equals(found.id())) && values.size() < 40) values.add(found);
        alternatives = List.copyOf(values);
    }
    public List<LyricLine> lines(ClientConfig.MusicSettings settings) { return active.found().lines(); }
    public ActiveLine current(long playbackMs, ClientConfig.MusicSettings settings) {
        if (!settings.enabled || "OFF".equals(settings.lyricsMode)) return null;
        List<LyricLine> lines = lines(settings);
        long time = playbackMs + offsetMs(settings);
        int index = LrcParser.indexAt(lines, time);
        if (index < 0) return null;
        LyricLine line = lines.get(index);
        long end = index + 1 < lines.size() ? lines.get(index + 1).timestampMs()
                : trackDurationMs > line.timestampMs() ? trackDurationMs : line.timestampMs() + 6000;
        if (time >= end || line.text().isBlank()) return null;
        return new ActiveLine(index, line, end);
    }
    public String currentLine(long playbackMs, ClientConfig.MusicSettings settings) {
        ActiveLine line = current(playbackMs, settings);
        return line == null ? "" : line.line().text();
    }
    public int countdownSeconds(long playbackMs, ClientConfig.MusicSettings settings) {
        if (!settings.enabled || "OFF".equals(settings.lyricsMode) || status() != Status.READY) return 0;
        for (LyricLine line : active.found().lines()) if (!line.text().isBlank()) {
            long remaining = line.timestampMs() - playbackMs - offsetMs(settings);
            return remaining > 0 && remaining <= 3000 ? (int) ((remaining + 999) / 1000) : 0;
        }
        return 0;
    }
    public double lineProgress(long playbackMs, ClientConfig.MusicSettings settings) {
        ActiveLine line = current(playbackMs, settings);
        return line == null ? 0 : Math.clamp((playbackMs + offsetMs(settings) - line.line().timestampMs())
                / (double) Math.max(1, line.endMs() - line.line().timestampMs()), 0, 1);
    }
    private static List<LyricLine> synced(String lrc) {
        List<LyricLine> lines = LrcParser.parse(lrc);
        return lines.stream().anyMatch(line -> !line.text().isBlank()) ? lines : List.of();
    }
    private static long firstCue(List<LyricLine> lines) {
        return lines.stream().filter(l -> !l.text().isBlank()).mapToLong(LyricLine::timestampMs).findFirst().orElse(-1);
    }
    private CompletableFuture<Found> fetchSources(String title, String artist, long duration, long token, String source, String preferred) {
        if ("KUGOU".equals(source)) return fetchKugou(title, artist, duration, token).exceptionally(f -> failed("KuGou", f));
        if ("NETEASE".equals(source)) return fetchNetease(title, artist, duration, token).exceptionally(f -> failed("NetEase", f));
        if ("LYRICS_OVH".equals(source)) return fetchOvh(title, artist, token).exceptionally(f -> failed("lyrics.ovh", f));
        var primary = fetch(title, artist, duration, token, preferred).exceptionally(f -> failed("LRCLIB", f));
        if ("LRCLIB".equals(source) || !preferred.isEmpty()) return primary;
        if (primary.isDone() && !primary.join().lines().isEmpty()) return primary;
        var kugou = fetchKugou(title, artist, duration, token).exceptionally(f -> failed("KuGou", f));
        if (kugou.isDone() && !kugou.join().lines().isEmpty()) return kugou;
        var netease = fetchNetease(title, artist, duration, token).exceptionally(f -> failed("NetEase", f));
        var providers = List.of(primary, kugou, netease);
        CompletableFuture<Found> result = new CompletableFuture<>();
        // The first timed result wins. Plain text never masks a still-pending synced version.
        for (var provider : providers) provider.thenAccept(f -> { if (!f.lines().isEmpty()) result.complete(f); });
        CompletableFuture.allOf(primary, kugou, netease).thenRun(() -> {
            if (result.isDone()) return;
            for (var provider : providers) if (provider.join().hasText()) { result.complete(provider.join()); return; }
            fetchOvh(title, artist, token).exceptionally(f -> failed("lyrics.ovh", f)).thenAccept(plain -> {
                if (plain.hasText()) { result.complete(plain); return; }
                Found first = primary.join();
                if (first.issue() == Issue.INSTRUMENTAL || isError(first.issue())) result.complete(first);
                else {
                    Found failure = providers.stream().map(CompletableFuture::join).filter(f -> isError(f.issue())).findFirst().orElse(plain);
                    result.complete(isError(failure.issue()) ? failure : first);
                }
            });
        });
        return result;
    }
    private CompletableFuture<Found> fetchOvh(String title, String artist, long token) {
        if (artist.isBlank()) return CompletableFuture.completedFuture(Found.empty("lyrics.ovh", Issue.MISSING_METADATA));
        var identity = LyricsIdentity.track(title, artist);
        String url = "https://api.lyrics.ovh/v1/" + encode(identity.artist()).replace("+", "%20")
                + "/" + encode(identity.title()).replace("+", "%20");
        return request(url, token).thenApply(json -> {
            List<LyricLine> plain = json.isJsonObject() ? plainLines(string(json.getAsJsonObject(), "lyrics")) : List.of();
            return new Found(List.of(), "lyrics.ovh", "", "", 0, plain.isEmpty() ? Issue.NO_MATCH : Issue.UNSYNCED, plain);
        });
    }
    private CompletableFuture<Found> fetchNetease(String title, String artist, long duration, long token) {
        if (artist.isBlank() || duration <= 0) return CompletableFuture.completedFuture(Found.empty("NetEase", Issue.MISSING_METADATA));
        var identity = LyricsIdentity.track(title, artist);
        String form = "s=" + encode(identity.artist() + " " + identity.title()) + "&type=1&limit=10&offset=0";
        return request("https://music.163.com/api/search/get", token, form)
                .thenCompose(json -> downloadNetease(selectNeteaseCandidates(json, title, artist, duration), 0, token));
    }
    private CompletableFuture<Found> downloadNetease(List<JsonObject> candidates, int index, long token) {
        if (index >= candidates.size() || index >= 3) return CompletableFuture.completedFuture(Found.empty("NetEase", Issue.NO_MATCH));
        var item = candidates.get(index);
        String id = numericId(item);
        return request("https://music.163.com/api/song/lyric?id=" + id + "&lv=1&kv=-1&tv=-1&yv=-1", token).thenCompose(json -> {
            String lrc = "";
            if (json.isJsonObject() && json.getAsJsonObject().has("lrc") && json.getAsJsonObject().get("lrc").isJsonObject())
                lrc = string(json.getAsJsonObject().getAsJsonObject("lrc"), "lyric");
            List<LyricLine> lines = synced(lrc);
            if(json.isJsonObject())for(String field:List.of("yrc","klyric")) {
                JsonElement part=json.getAsJsonObject().get(field);
                if(part!=null&&part.isJsonObject()) {
                    var timed=WordTiming.provider(string(part.getAsJsonObject(),"lyric"),false);
                    if(!timed.isEmpty()){lines=timed;break;}
                }
            }
            // An instrumental placeholder is metadata, not a one-line lyric.
            if (lrc.contains("纯音乐") || lrc.contains("请欣赏")) lines = List.of();
            if (lines.isEmpty()) return downloadNetease(candidates, index + 1, token);
            return CompletableFuture.completedFuture(new Found(lines, "NetEase", id, "", number(item, "duration") / 1000, Issue.NONE));
        });
    }
    static List<JsonObject> selectNeteaseCandidates(JsonElement json, String title, String artist, long duration) {
        if (duration <= 0 || artist.isBlank() || !json.isJsonObject()) return List.of();
        var root = json.getAsJsonObject();
        if (!root.has("result") || !root.get("result").isJsonObject()) return List.of();
        var result = root.getAsJsonObject("result");
        if (!result.has("songs") || !result.get("songs").isJsonArray()) return List.of();
        var candidates = new ArrayList<JsonObject>();
        for (var value : result.getAsJsonArray("songs")) {
            if (!value.isJsonObject()) continue;
            var song = value.getAsJsonObject();
            if (!song.has("artists") || !song.get("artists").isJsonArray()) continue;
            var names = new ArrayList<String>();
            for (var a : song.getAsJsonArray("artists")) if (a.isJsonObject()) names.add(string(a.getAsJsonObject(), "name"));
            double length = number(song, "duration");
            if (LyricsIdentity.matches(title, artist, string(song, "name"), String.join(", ", names))
                    && Double.isFinite(length) && length > 0 && Math.abs(length - duration) <= 2000
                    && !numericId(song).isEmpty()) candidates.add(song);
        }
        candidates.sort(Comparator.comparingDouble(c -> Math.abs(number(c, "duration") - duration)));
        return List.copyOf(candidates.subList(0, Math.min(3, candidates.size())));
    }
    static List<LyricLine> plainLines(String text) {
        if (text == null || text.isBlank() || text.length() > MAX_BODY) return List.of();
        var lines = new ArrayList<LyricLine>();
        for (String raw : text.split("\\R")) {
            String line = raw.replaceAll("§.", "").replaceAll("[\\p{Cntrl}\\p{Cf}]", " ").strip();
            if (line.isBlank()) continue;
            int end = line.offsetByCodePoints(0, Math.min(512, line.codePointCount(0, line.length())));
            lines.add(new LyricLine(-1, line.substring(0, end)));
            if (lines.size() >= 8192) break;
        }
        return List.copyOf(lines);
    }
    private CompletableFuture<Found> fetchKugou(String title, String artist, long duration, long token) {
        if (artist.isBlank() || duration <= 0) return CompletableFuture.completedFuture(Found.empty("KuGou", Issue.MISSING_METADATA));
        LyricsIdentity.Track identity = LyricsIdentity.track(title, artist);
        String url = "https://lyrics.kugou.com/search?ver=1&client=pc&man=yes&keyword="
                + encode(identity.artist() + " - " + identity.title()) + "&duration=" + duration;
        return request(url, token).thenCompose(json -> downloadKugou(selectKugouCandidates(json, title, artist, duration), 0, token));
    }
    private CompletableFuture<Found> downloadKugou(List<JsonObject> candidates, int index, long token) {
        if (index >= candidates.size() || index >= 3) return CompletableFuture.completedFuture(Found.empty("KuGou", Issue.NO_MATCH));
        var item = candidates.get(index);
        String query="&charset=utf8&id="+encode(string(item,"id"))+"&accesskey="+encode(string(item,"accesskey"));
        return request("https://lyrics.kugou.com/download?ver=1&client=pc&fmt=krc"+query,token)
                .handle((json,error)->error==null?parseKugou(json):List.<LyricLine>of())
                .thenCompose(words->words.stream().anyMatch(LyricLine::wordTimed)?CompletableFuture.completedFuture(words):
                        request("https://lyrics.kugou.com/download?ver=1&client=pc&fmt=lrc"+query,token).thenApply(LyricsService::parseKugou))
                .thenCompose(lines->lines.isEmpty()?downloadKugou(candidates,index+1,token):
                        CompletableFuture.completedFuture(new Found(lines,"KuGou",string(item,"id"),"",number(item,"duration")/1000,Issue.NONE)));
    }
    static List<JsonObject> selectKugouCandidates(JsonElement json, String title, String artist, long duration) {
        if (json == null || !json.isJsonObject() || !json.getAsJsonObject().has("candidates")
                || !json.getAsJsonObject().get("candidates").isJsonArray() || duration <= 0 || artist.isBlank()) return List.of();
        List<JsonObject> candidates = new ArrayList<>();
        for (var element : json.getAsJsonObject().getAsJsonArray("candidates")) {
            if (!element.isJsonObject()) continue;
            var c = element.getAsJsonObject(); double length = number(c, "duration");
            if (LyricsIdentity.matches(title, artist, string(c, "song"), string(c, "singer"))
                    && Double.isFinite(length) && length > 0 && Math.abs(length - duration) <= 2000
                    && string(c, "id").matches("[0-9]{1,20}") && string(c, "accesskey").matches("[A-Za-z0-9]{1,128}")) candidates.add(c);
        }
        candidates.sort(Comparator.comparingDouble(c -> Math.abs(number(c, "duration") - duration)));
        return List.copyOf(candidates.subList(0, Math.min(3, candidates.size())));
    }
    static List<LyricLine> parseKugou(JsonElement json) {
        if (json == null || !json.isJsonObject()) return List.of();
        String encoded = string(json.getAsJsonObject(), "content");
        if (encoded.length() > MAX_BODY) return List.of();
        try {
            byte[] data=Base64.getDecoder().decode(encoded);
            if(data.length>=4&&data[0]=='k'&&data[1]=='r'&&data[2]=='c'&&data[3]=='1')return WordTiming.decodeKrc(data);
            return synced(new String(data,StandardCharsets.UTF_8));
        }
        catch (IllegalArgumentException malformed) { return List.of(); }
    }
    private CompletableFuture<Found> fetch(String title, String artist, long duration, long token, String preferred) {
        if (preferred.matches("[0-9]{1,20}")) return request("https://lrclib.net/api/get/" + preferred, token)
                .thenCompose(json -> {
                    var found = matchOne(json, title, artist, duration);
                    return found.lines().isEmpty() ? fetch(title, artist, duration, token, "") : CompletableFuture.completedFuture(found);
                });
        var identity = LyricsIdentity.track(title, artist);
        String query = "?track_name=" + encode(identity.title()) + "&artist_name=" + encode(identity.artist());
        if (duration > 0) query += "&duration=" + duration / 1000.0;
        var exact = artist.isBlank() || duration <= 0 || duration > 3_600_000
                ? CompletableFuture.completedFuture((JsonElement)new JsonObject()) : request("https://lrclib.net/api/get" + query, token);
        return exact.thenCompose(json -> {
            Found found = matchOne(json, title, artist, duration);
            if (!found.lines().isEmpty()) return CompletableFuture.completedFuture(found);
            return search(title, artist, duration, token, false).thenApply(results -> {
                Found best = choose(results, artist, duration);
                return !best.hasText() && found.issue() != Issue.NO_MATCH ? found : best;
            });
        });
    }
    private CompletableFuture<List<Found>> search(String title, String artist, long duration, long token, boolean all) {
        var identity = LyricsIdentity.track(title, artist);
        String query = "https://lrclib.net/api/search?q=" + encode((identity.title() + " " + identity.artist()).strip());
        return request(query, token).thenCompose(json -> {
            List<Found> first = matches(json, title, artist, duration);
            if (artist.isBlank() || !all && first.stream().anyMatch(f -> !f.lines().isEmpty())) return CompletableFuture.completedFuture(first);
            // The API caps free-text results at 20. Separate fields avoid popular title/artist collisions.
            String structured = "https://lrclib.net/api/search?track_name=" + encode(identity.title()) + "&artist_name=" + encode(identity.artist());
            return request(structured, token).handle((more, failure) -> {
                if (failure != null && first.isEmpty()) throw new CompletionException(failure);
                List<Found> result = new ArrayList<>(first);
                if (failure == null) result.addAll(matches(more, title, artist, duration));
                return result;
            });
        });
    }
    private static Found matchOne(JsonElement json, String title, String artist, long duration) {
        JsonArray array = new JsonArray(); array.add(json);
        return choose(matches(array, title, artist, duration), artist, duration);
    }
    static List<LyricLine> selectSearchResult(JsonElement results, String title, String artist, long duration) {
        return choose(matches(results, title, artist, duration), artist, duration).lines();
    }
    private static List<Found> matches(JsonElement results, String title, String artist, long duration) {
        if (results == null || !results.isJsonArray() || LyricsIdentity.normalize(title).isEmpty()) return List.of();
        List<Found> candidates = new ArrayList<>();
        for (JsonElement element : results.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject item = element.getAsJsonObject();
            if (!LyricsIdentity.matches(title, artist, string(item, "trackName"), string(item, "artistName"))) continue;
            double length = number(item, "duration");
            if (!Double.isFinite(length) || length < 0 || duration > 0 && (length <= 0 || Math.abs(length - duration / 1000.0) > MAX_DURATION_DIFFERENCE_SECONDS)) continue;
            List<LyricLine> lines = synced(string(item, "syncedLyrics"));
            Issue issue = !lines.isEmpty() ? Issue.NONE : !string(item, "plainLyrics").isBlank() ? Issue.UNSYNCED
                    : item.has("instrumental") && item.get("instrumental").isJsonPrimitive() && item.get("instrumental").getAsString().equals("true") ? Issue.INSTRUMENTAL : Issue.NO_MATCH;
            String id = item.has("id") && item.get("id").isJsonPrimitive() ? item.get("id").getAsString() : "";
            if (!id.matches("[0-9]{1,20}")) id = "";
            candidates.add(new Found(lines, "LRCLIB", id, metadata(string(item, "albumName")), length, issue,
                    lines.isEmpty() ? plainLines(string(item, "plainLyrics")) : List.of()));
        }
        // A title-only search must not silently choose among performers, even with similar duration.
        if (artist.isBlank()) {
            Set<String> performers = new HashSet<>();
            for (JsonElement e : results.getAsJsonArray()) if (e.isJsonObject()) {
                var item = e.getAsJsonObject(); double length = number(item, "duration");
                if (LyricsIdentity.normalize(string(item, "trackName")).equals(LyricsIdentity.normalize(title))
                        && (duration <= 0 || length > 0 && Math.abs(length - duration / 1000.0) <= 2)) performers.add(LyricsIdentity.normalize(string(item, "artistName")));
            }
            if (performers.size() > 1) return List.of();
        }
        return candidates;
    }
    private static Found choose(List<Found> candidates, String artist, long duration) {
        if (candidates.isEmpty()) return Found.empty("LRCLIB", Issue.NO_MATCH);
        if (duration <= 0) {
            double first = candidates.getFirst().duration();
            if (candidates.stream().anyMatch(f -> Math.abs(f.duration() - first) > 2)) return Found.empty("LRCLIB", Issue.NO_MATCH);
        }
        return candidates.stream().min(Comparator.<Found>comparingInt(f -> !f.lines().isEmpty() ? 0 : f.hasText() ? 1 : 2)
                .thenComparingDouble(f -> duration > 0 ? Math.abs(f.duration() - duration / 1000.0) : 0)).orElseThrow();
    }
    private CompletableFuture<JsonElement> request(String url, long token) { return request(url, token, null); }
    private synchronized CompletableFuture<JsonElement> request(String url, long token, String form) {
        return CompletableFuture.failedFuture(new java.io.IOException("offline_edition"));
    }
    private static final class LyricsHttpException extends RuntimeException {
        final int code;
        LyricsHttpException(int code) { super("Lyrics HTTP " + code); this.code = code; }
    }
    private static Found failed(String source, Throwable failure) {
        while (failure.getCause() != null && (failure instanceof CompletionException || failure instanceof ExecutionException)) failure = failure.getCause();
        Issue issue = failure instanceof LyricsHttpException http ? http.code == 429 ? Issue.RATE_LIMITED : Issue.HTTP_ERROR
                : failure instanceof IllegalArgumentException ? Issue.INVALID_RESPONSE : Issue.NETWORK;
        return Found.empty(source, issue);
    }
    private static boolean isError(Issue issue) { return issue == Issue.RATE_LIMITED || issue == Issue.HTTP_ERROR || issue == Issue.NETWORK || issue == Issue.INVALID_RESPONSE; }
    private static String numericId(JsonObject value) {
        JsonElement element = value.get("id");
        String id = element != null && element.isJsonPrimitive() ? element.getAsString() : "";
        return id.matches("[0-9]{1,20}") ? id : "";
    }
    private static String string(JsonObject value, String name) {
        JsonElement element = value.get(name);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() ? element.getAsString() : "";
    }
    private static double number(JsonObject value, String name) {
        try { return value.has(name) && !value.get(name).isJsonNull() ? value.get(name).getAsDouble() : 0; }
        catch (RuntimeException ignored) { return 0; }
    }
    private static String metadata(String value) {
        String text = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFC).replaceAll("[\\p{Cntrl}]", " ").strip();
        return text.substring(0, text.offsetByCodePoints(0, Math.min(text.codePointCount(0, text.length()), 300)));
    }
    private static String identity(String title, String artist, long duration) {
        return title.toLowerCase(Locale.ROOT) + "\u0000" + artist.toLowerCase(Locale.ROOT) + "\u0000" + duration / 1000;
    }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private void cancelRequests() {
        var pending = List.copyOf(requests); requests.clear();
        pending.forEach(f -> f.cancel(true));
    }
    private void reset() {
        generation++; trackKey = ""; identity = ""; trackDurationMs = 0;
        active = Lyrics.empty(Status.DISABLED); alternatives = List.of(); alternativesLoading = false; alternativesIssue = Issue.NONE;
        cancelRequests();
    }
    @Override public synchronized void close() {
        closed = true; reset(); cache.clear();
        if (http != null) http.shutdownNow();
    }

    /** Cancels the HTTP subscription before a response can grow beyond the fixed bound. */
    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private long received;
        private boolean ended;
        @Override public CompletionStage<byte[]> getBody() { return delegate.getBody(); }
        @Override public void onSubscribe(Flow.Subscription value) { subscription = value; delegate.onSubscribe(value); }
        @Override public void onNext(List<ByteBuffer> buffers) {
            if (ended) return;
            for (ByteBuffer buffer : buffers) received += buffer.remaining();
            if (received > MAX_BODY) {
                ended = true;
                subscription.cancel();
                delegate.onError(new IOException("Lyrics response exceeds limit"));
            } else delegate.onNext(buffers);
        }
        @Override public void onError(Throwable failure) { if (!ended) { ended = true; delegate.onError(failure); } }
        @Override public void onComplete() { if (!ended) { ended = true; delegate.onComplete(); } }
    }
}
