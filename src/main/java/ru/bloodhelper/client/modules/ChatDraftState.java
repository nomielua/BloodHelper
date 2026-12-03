package ru.bloodhelper.client.modules;

/** Pure, bounded session state. No history, disk writes or automatic sends. */
public final class ChatDraftState {
    public record Draft(String text, int cursor, int anchor) {
        public Draft {
            text = text == null ? "" : text.substring(0, Math.min(256, text.length()));
            cursor = Math.clamp(cursor, 0, text.length());
            anchor = Math.clamp(anchor, 0, text.length());
        }
    }
    private Object connection;
    private Object settings;
    private Draft draft;

    public void update(Object nextConnection, Object nextSettings, boolean enabled) {
        if (!enabled || nextConnection == null || connection != nextConnection || settings != nextSettings) draft = null;
        connection = enabled ? nextConnection : null;
        settings = enabled ? nextSettings : null;
    }

    public Draft restore(String initial) {
        return connection != null && (initial == null || initial.isEmpty()) ? draft : null;
    }

    public void closed(Object owner, String text, int cursor, int anchor, boolean sent, boolean commandEntry) {
        if (connection == null || owner != connection) return;
        String value = text == null ? "" : text;
        // Opening '/' or editing a command must never replace an unfinished normal message.
        if (value.stripLeading().startsWith("/") || commandEntry && value.isBlank()) return;
        draft = sent || value.isBlank() ? null : new Draft(value, cursor, anchor);
    }

    public void clear() { connection = null; settings = null; draft = null; }
}
