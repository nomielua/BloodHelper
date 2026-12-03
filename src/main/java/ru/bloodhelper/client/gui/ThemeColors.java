package ru.bloodhelper.client.gui;

import java.awt.Color;
import java.util.Locale;
import java.util.OptionalInt;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.ConfigStore;

/** Neutral reading colours, explicit accents and separate dark/light surface roles. */
public final class ThemeColors {
    private ThemeColors() {}

    public static int accent() { return ConfigStore.get().accent | 0xFF000000; }
    public static boolean light() { return "LIGHT".equals(ConfigStore.get().themeMode); }
    private static int cachedAccent;
    private static boolean cachedLight;
    private static final java.util.Map<Integer,Integer> textCache = new java.util.HashMap<>();
    private static final java.util.Map<Integer,Integer> iconCache = new java.util.HashMap<>();
    private static final java.util.Map<Integer,Integer> surfaceCache = new java.util.HashMap<>();
    public static int text(int original) { return cached(original, true); }
    public static int icon(int original) { return cached(original, false); }
    private static int cached(int original, boolean text) {
        int accent = accent();
        boolean light = light();
        if (cachedAccent != accent || cachedLight != light) {
            textCache.clear(); iconCache.clear(); surfaceCache.clear(); cachedAccent = accent; cachedLight = light;
        }
        var cache = text ? textCache : iconCache;
        int key = original & 0xFFFFFF;
        if (cache.size() > 512) cache.clear();
        int rgb = cache.computeIfAbsent(key, ignored -> text ? text(original,accent,light) : icon(original,accent,light));
        return alphaOf(original,rgb);
    }
    public static int surface(int original) {
        int accent = accent(); boolean light = light();
        if (cachedAccent != accent || cachedLight != light) {
            textCache.clear(); iconCache.clear(); surfaceCache.clear(); cachedAccent = accent; cachedLight = light;
        }
        if (surfaceCache.size() > 512) surfaceCache.clear();
        int rgb = surfaceCache.computeIfAbsent(original & 0xFFFFFF, ignored -> surface(original,accent,light));
        return alphaOf(original,rgb);
    }
    public static int line() { return light() ? 0xFFC6CDD6 : 0xFF363D48; }
    public static int selectedSurface() { return light() ? 0xFFE1E6ED : 0xFF252D39; }
    public static int text(int original, int accent) {
        return text(original, accent, false);
    }
    public static int icon(int original, int accent) {
        return icon(original, accent, false);
    }
    public static int text(int original, int accent, boolean light) {
        return foreground(original, accent, light, 4.5);
    }
    public static int icon(int original, int accent, boolean light) {
        return foreground(original, accent, light, 3);
    }
    private static int foreground(int original, int accent, boolean light, double minimumContrast) {
        double emphasis = brightness(original);
        int r=(original>>>16)&255, g=(original>>>8)&255, b=original&255;
        boolean coloured = Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b)) > 48;
        int neutral = light ? emphasis>.72 ? 0x202630 : emphasis>.48 ? 0x485360 : 0x56616F
                : emphasis>.72 ? 0xE8ECF2 : emphasis>.48 ? 0xADB7C5 : 0x929EAF;
        // Explicit status/accent colours keep their meaning; ordinary labels stay neutral.
        int value = coloured ? original & 0xFFFFFF : neutral;
        return alphaOf(original, readable(value, surface(0xFF25272C, accent, light), minimumContrast));
    }
    private static int readable(int color, int background, double minimumContrast) {
        if (contrast(color,background) >= minimumContrast) return color;
        int target = luminance(background) > .45 ? 0 : 0xFFFFFF;
        double low = 0, high = 1;
        for (int i = 0; i < 11; i++) {
            double mid = (low + high) * .5;
            if (contrast(mix(color,target,mid),background) < minimumContrast) low = mid;
            else high = mid;
        }
        return mix(color, target, high);
    }
    private static double contrast(int a,int b) {
        double first=luminance(a),second=luminance(b);
        return (Math.max(first,second)+.05)/(Math.min(first,second)+.05);
    }
    private static double luminance(int rgb) {
        return .2126 * linear((rgb >>> 16) & 255) + .7152 * linear((rgb >>> 8) & 255) + .0722 * linear(rgb & 255);
    }
    private static double linear(int channel) {
        double c = channel / 255.;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }
    public static int surface(int original, int accent) {
        return surface(original,accent,false);
    }
    public static int surface(int original, int accent, boolean light) {
        double level = brightness(original);
        int neutral = gray((int)Math.round(light ? 250 - 56 * level : 15 + 40 * level));
        return alphaOf(original, mix(neutral, accent, light ? .008 : .025));
    }
    public static int timestamp() { return timestamp(accent()); }
    public static int timestamp(int accent) { return readable(accent & 0xFFFFFF, 0x151515, 4.5) & 0xFFFFFF; }
    public static int defaultAccent() { return ClientConfig.DEFAULT_ACCENT; }
    private static int alphaOf(int original, int rgb) { return (original & 0xFF000000) | (rgb & 0xFFFFFF); }
    private static int gray(int value) { return value << 16 | value << 8 | value; }
    private static double brightness(int rgb) {
        return (.2126 * ((rgb >>> 16) & 255) + .7152 * ((rgb >>> 8) & 255) + .0722 * (rgb & 255)) / 255.;
    }
    private static int mix(int first, int second, double amount) {
        double t = Math.clamp(amount, 0, 1);
        int r = (int)Math.round(((first >>> 16) & 255) * (1 - t) + ((second >>> 16) & 255) * t);
        int g = (int)Math.round(((first >>> 8) & 255) * (1 - t) + ((second >>> 8) & 255) * t);
        int b = (int)Math.round((first & 255) * (1 - t) + (second & 255) * t);
        return r << 16 | g << 8 | b;
    }
    public static int hsv(double hue, double saturation, double value) {
        if (!Double.isFinite(hue)) hue = 0;
        hue = hue - Math.floor(hue);
        return Color.HSBtoRGB((float)hue, finiteUnit(saturation), finiteUnit(value));
    }
    public static float[] hsv(int rgb) {
        return Color.RGBtoHSB((rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255, null);
    }
    private static float finiteUnit(double value) { return (float)(Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0); }
    public static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }
    public static OptionalInt parseHex(String value) {
        if (value == null) return OptionalInt.empty();
        String digits = value.startsWith("#") ? value.substring(1) : value;
        if (!digits.matches("[0-9a-fA-F]{6}")) return OptionalInt.empty();
        return OptionalInt.of(0xFF000000 | Integer.parseInt(digits, 16));
    }
}
