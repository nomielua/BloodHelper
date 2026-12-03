package ru.bloodhelper.client.notifications;

/** Plain notification text, never commands, scripts or markup. */
public record DesktopNotification(String title, String body, boolean sound) {
    public DesktopNotification {
        title = plain(title, 63);
        body = plain(body, 255);
    }

    static String plain(String text, int limit) {
        if (text == null) return "";
        StringBuilder result = new StringBuilder(Math.min(limit, text.length()));
        for (int i = 0; i < text.length();) {
            int code = text.codePointAt(i);
            i += Character.charCount(code);
            if (Character.isISOControl(code) || Character.getType(code) == Character.FORMAT
                    || code >= Character.MIN_SURROGATE && code <= Character.MAX_SURROGATE) continue;
            if (result.length() + Character.charCount(code) > limit) break;
            result.appendCodePoint(code);
        }
        return result.toString();
    }
}
