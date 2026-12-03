package ru.bloodhelper.client.config;

import java.nio.charset.StandardCharsets;

/** BloodHelper presence preferences. Application identity is built in, never user configuration. */
public final class DiscordPresenceSettings {
    // New installs enable RPC; deserializing an existing explicit false preserves the choice.
    public boolean enabled = true;
    public boolean showNickname = true;
    public boolean showServerIcon = true;
    public String activityMode = "SERVER";
    public String customText = "";
    public boolean showTrack = false;
    public boolean showElapsed = true;

    public void sanitize() {
        activityMode = "CUSTOM".equals(activityMode) ? "CUSTOM" : "SERVER";
        customText = text(customText, 128);
    }

    /** Conservative UTF-8 byte limit, without splitting Unicode or exposing control codes. */
    public static String text(String value, int limit) {
        if (value == null || limit <= 0) return "";
        StringBuilder result = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i); i += Character.charCount(cp);
            if (cp == 0xA7 && i < value.length()) { i += Character.charCount(value.codePointAt(i)); continue; }
            if (Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT
                    || Character.getType(cp) == Character.SURROGATE) continue;
            String part = new String(Character.toChars(cp));
            int size = part.getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > limit) break;
            result.append(part); bytes += size;
        }
        return result.toString().strip();
    }
}
