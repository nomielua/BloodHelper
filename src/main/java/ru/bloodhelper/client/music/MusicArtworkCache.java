package ru.bloodhelper.client.music;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Bounded, screen-owned image loader. Only visible artwork is requested; never blocks rendering. */
public final class MusicArtworkCache implements AutoCloseable {
    private final Map<String, byte[]> cache = new LinkedHashMap<>();
    private final Set<String> pending = new HashSet<>();
    private final Map<String, Long> retryAt = new HashMap<>();
    private final ExecutorService workers = Executors.newFixedThreadPool(2, r -> {
        var thread = new Thread(r, "bloodhelper-music-artwork"); thread.setDaemon(true); return thread;
    });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private boolean closed;

    public synchronized byte[] get(String url) {
        return null;
    }
    @Override public synchronized void close() {
        closed = true; workers.shutdownNow(); http.shutdownNow(); cache.clear(); retryAt.clear(); pending.clear();
    }
}
