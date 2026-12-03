package ru.bloodhelper.client.modules;
import java.util.Locale;
public final class ItemSearchQuery {
    private ItemSearchQuery() {}
    public static String normalize(String text) {
        return text == null ? "" : text.replaceAll("§.", "").toLowerCase(Locale.ROOT).replace('ё','е').strip();
    }
    public static boolean matches(String text, String query) {
        String haystack = normalize(text);
        for (String token : normalize(query).split("\\s+")) if (!haystack.contains(token)) return false;
        return true;
    }
}
