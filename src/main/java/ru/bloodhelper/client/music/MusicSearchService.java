package ru.bloodhelper.client.music;

import com.google.gson.*;
import java.io.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static ru.bloodhelper.client.music.MusicSearchResult.*;

/** Screen-owned explicit searches. Closing/editing the search cancels stale work and native actions. */
public final class MusicSearchService implements AutoCloseable {
    private static final int MAX_BODY = 524_288;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r, "bloodhelper-music-search"); t.setDaemon(true); return t; });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    private volatile MusicSearchResult result = MusicSearchResult.empty(Provider.YANDEX, "", Status.IDLE);
    private volatile byte[] artwork;
    private Future<?> task;
    private Process nativeProcess;
    private long generation;
    private boolean closed;

    public MusicSearchService() {}
    public MusicSearchService(MusicSearchResult retained, byte[] cover) {
        if (retained != null) result = new MusicSearchResult(retained.provider(), retained.query(),
                retained.status() == Status.LOADING || retained.status() == Status.OPENING || retained.status() == Status.CONNECTING
                    ? retained.tracks().isEmpty() ? Status.IDLE : Status.READY : retained.status(),
                retained.tracks(), retained.artist(), retained.page(), retained.total());
        artwork = cover;
    }
    public MusicSearchResult result() { return result; }
    public byte[] artwork() { return artwork; }
    public synchronized void reset(Provider provider, String query) {
        cancel(); artwork = null; result = MusicSearchResult.empty(provider, cleanQuery(query), Status.IDLE);
    }
    public synchronized void search(Provider provider, String value) {
        result = MusicSearchResult.empty(provider, cleanQuery(value), Status.UNSUPPORTED);
    }
    public synchronized void searchArtist(Provider provider, Artist artist, int page) {
        result = MusicSearchResult.empty(provider, "", Status.UNSUPPORTED);
    }
    /** NativeImage expects PNG on supported Minecraft versions; normalize JPEG off the render thread. */
    static byte[] smallPng(byte[] bytes) {
        try (var input = javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) return null;
            var readers = javax.imageio.ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (reader.getWidth(0) <= 0 || reader.getHeight(0) <= 0 || reader.getWidth(0) > 2048 || reader.getHeight(0) > 2048) return null;
                var image = reader.read(0);
                if (image.getWidth() > 512 || image.getHeight() > 512) {
                    double scale = 320.0 / Math.max(image.getWidth(), image.getHeight());
                    var resized = new java.awt.image.BufferedImage(Math.max(1, (int)Math.round(image.getWidth() * scale)),
                            Math.max(1, (int)Math.round(image.getHeight() * scale)), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    var graphics = resized.createGraphics();
                    try {
                        graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        graphics.drawImage(image, 0, 0, resized.getWidth(), resized.getHeight(), null);
                    } finally { graphics.dispose(); image.flush(); }
                    image = resized;
                }
                try (var output = new ByteArrayOutputStream()) {
                    if (!javax.imageio.ImageIO.write(image, "png", output) || output.size() > MAX_BODY) return null;
                    return output.toByteArray();
                } finally { image.flush(); }
            }
            finally { reader.dispose(); }
        } catch (IOException | RuntimeException invalid) { return null; }
    }
    public synchronized void open(MusicSearchResult expected, Track track) {
    }
    /** A separate explicit action: the screen explains that first-time connection restarts only Yandex. */
    public synchronized void connectYandex(MusicSearchResult expected) {
    }
    private synchronized void publish(long token, MusicSearchResult value) { if (!closed && token == generation) result = value; }
    private void cancel() {
        generation++;
        if (task != null) { task.cancel(true); task = null; }
        if (nativeProcess != null) { nativeProcess.destroyForcibly(); nativeProcess = null; }
    }
    @Override public synchronized void close() {
        if (closed) return;
        closed = true; cancel(); worker.shutdownNow(); http.shutdownNow();
    }
    private JsonObject nativeRequest(String mode, String query, String id, long token) throws Exception {
        return nativeRequest(mode, query, id, token, null);
    }
    private JsonObject nativeRequest(String mode, String query, String id, long token, Track track) throws Exception {
        throw new IOException("offline_edition");
    }
    static Status status(JsonObject answer) {
        try { return Status.valueOf(MusicSearchCatalog.string(answer, "status").toUpperCase(Locale.ROOT)); }
        catch (RuntimeException invalid) { return Status.UNAVAILABLE; }
    }
    static MusicSearchResult readNative(JsonObject answer, String query) {
        Status state = status(answer); var tracks = new ArrayList<Track>(); var ids = new HashSet<String>();
        if (state == Status.READY && answer.has("tracks") && answer.get("tracks").isJsonArray()) {
            for (JsonElement entry : answer.getAsJsonArray("tracks")) {
                if (tracks.size() >= 20) break;
                try {
                    JsonObject row = entry.getAsJsonObject(); String id = MusicSearchCatalog.string(row, "id"), title = MusicSearchCatalog.string(row, "title"), artist = MusicSearchCatalog.string(row, "artist");
                    if (!id.matches("[0-9a-f.:-]{1,220}") || title.isBlank() || artist.isBlank() || !ids.add(id)) continue;
                    String uri = MusicSearchCatalog.string(row, "uri");
                    var people = new ArrayList<Artist>();
                    if (row.has("artists") && row.get("artists").isJsonArray()) for (var entryArtist : row.getAsJsonArray("artists")) {
                        var person = entryArtist.getAsJsonObject(); String artistUri = MusicSearchCatalog.string(person, "uri"), name = MusicSearchCatalog.string(person, "name");
                        if (artistUri.matches("spotify:artist:[A-Za-z0-9]{22}") && !name.isBlank()) people.add(new Artist(artistUri, name, artistUri));
                        if (people.size() == 12) break;
                    }
                    if (people.isEmpty()) people.add(new Artist("", artist, ""));
                    tracks.add(new Track(id, title, artist, Math.clamp(row.get("durationMs").getAsLong(), 0, 86_400_000L), true,
                            people, uri.matches("spotify:track:[A-Za-z0-9]{22}") ? uri : ""));
                } catch (RuntimeException invalidRow) { }
            }
            if (tracks.isEmpty()) state = Status.EMPTY;
        }
        return new MusicSearchResult(Provider.SPOTIFY, query, state, tracks);
    }
    static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription; private long bytes;
        public CompletionStage<byte[]> getBody() { return delegate.getBody(); }
        public void onSubscribe(Flow.Subscription value) { subscription = value; delegate.onSubscribe(value); }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) bytes += buffer.remaining();
            if (bytes > MAX_BODY) { subscription.cancel(); delegate.onError(new IOException("Search response too large")); }
            else delegate.onNext(buffers);
        }
        public void onError(Throwable failure) { delegate.onError(failure); }
        public void onComplete() { delegate.onComplete(); }
    }
}
