package ru.bloodhelper.client.config;

/** Local display preferences only: never changes received data, messages, or the account. */
public final class StreamerSettings {
    public boolean enabled = false;
    public boolean hideChat = true;
    public boolean hideCoordinates = true;
    public boolean hideServerAddress = true;
    public boolean hideNickname = true;
    public boolean hideServerOverlays = true;
    public boolean hideNametags = true;

    public void sanitize() { /* Boolean-only settings deliberately have no coercion or side effects. */ }

    public boolean hidesChat() { return enabled && hideChat; }
    public boolean hidesCoordinates() { return enabled && hideCoordinates; }
    public boolean hidesServerAddress() { return enabled && hideServerAddress; }
    public boolean hidesNickname() { return enabled && hideNickname; }
    public boolean hidesServerOverlays() { return enabled && hideServerOverlays; }
    public boolean hidesNametags() { return enabled && hideNametags; }
    public boolean hidesDebug() { return enabled && (hideCoordinates || hideServerAddress || hideNickname); }
    public String displayName(String original) { return hidesNickname() ? "Streamer" : original; }
}
