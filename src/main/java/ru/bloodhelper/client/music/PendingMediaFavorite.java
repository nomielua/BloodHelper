package ru.bloodhelper.client.music;

/** Prevents double clicks while waiting for a real player acknowledgement. */
final class PendingMediaFavorite {
    private MediaFavoriteCommand command;
    private long queuedAt;

    void queued(MediaFavoriteCommand value, long now) { command = value; queuedAt = now; }
    void clear() { command = null; }
    void rejected(String wire) { if (command != null && command.encode().equals(wire)) clear(); }
    boolean active(MediaSnapshot snapshot, long now) {
        if (command != null && (now - queuedAt >= 10_000_000_000L
                || !command.trackToken().equals(snapshot.trackToken())
                || snapshot.favorite().requestId() >= command.requestId()
                || snapshot.favorite().saved())) clear();
        return command != null;
    }
}
