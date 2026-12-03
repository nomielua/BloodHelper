package ru.bloodhelper.client.music;

/** A full-player gesture remains bound to its original track through a delayed native ACK. */
public final class PlayerSeekState {
    private String token = "";
    private long duration, position, request, queued;
    private boolean dragging;
    public boolean dragging() { return dragging; }
    public String token() { return token; }
    public long target() { return position; }
    public boolean begin(MediaSnapshot sample, double ratio) {
        cancel();
        if (!sample.available() || !sample.canSeek() || sample.trackToken().isEmpty() || sample.durationMs() <= 0) return false;
        token = sample.trackToken(); duration = sample.durationMs(); dragging = true; move(ratio); return true;
    }
    public void move(double ratio) { if (dragging) position = Math.round(duration * (Double.isFinite(ratio) ? Math.clamp(ratio, 0, 1) : 0)); }
    public void submitted(long id, long now) { dragging = false; request = id; queued = now; if (id <= 0) cancel(); }
    public long observe(MediaSnapshot sample, long now) {
        if (!token.equals(sample.trackToken()) || !sample.canSeek()) cancel();
        if (request > 0 && (now - queued >= 2_000_000_000L || now < queued
                || sample.seekRequestId() == request && !sample.seekAccepted()
                || MediaSeekConfirmation.arrived(sample, request, position, now - queued))) cancel();
        return dragging || request > 0 ? position : sample.playbackPosition(now);
    }
    public void cancel() { token = ""; dragging = false; request = 0; }
}
