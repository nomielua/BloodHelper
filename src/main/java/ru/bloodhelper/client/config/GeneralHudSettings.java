package ru.bloodhelper.client.config;

import java.util.LinkedHashMap;
import java.util.Map;

/** Independent anchors; the parent switch retains each widget's preference. */
public final class GeneralHudSettings {
    public enum Metric {
        FPS("FPS", "FPS"), CPS("CPS", "CPS"), RAM("Использование ОЗУ", "Memory usage"),
        COMPASS("Компас", "Compass"), PLAYTIME("Время игры", "Play time"), DAYS("День мира", "World day"),
        KEYS("Нажатые клавиши", "Keystrokes"), SPEED("Скорость движения", "Movement speed");
        public final String ru, en;
        Metric(String ru, String en) { this.ru = ru; this.en = en; }
        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public boolean enabled;
    public String keysStyle = "KEYCAPS";
    public Map<String, ClientConfig.WidgetSettings> widgets = new LinkedHashMap<>();
    public GeneralHudSettings() { for (Metric m : Metric.values()) widgets.put(m.key(), defaults(m)); }
    private static ClientConfig.WidgetSettings defaults(Metric m) {
        var s = new ClientConfig.WidgetSettings();
        s.enabled = m == Metric.FPS;
        s.position = new ClientConfig.HudPosition(.02 + (m.ordinal() / 4) * .20, .16 + (m.ordinal() % 4) * .12);
        return s;
    }
    public ClientConfig.WidgetSettings get(Metric m) { return widgets.get(m.key()); }
    public void sanitize() {
        keysStyle = "LETTERS".equals(keysStyle) ? "LETTERS" : "KEYCAPS";
        Map<String, ClientConfig.WidgetSettings> clean = new LinkedHashMap<>();
        for (Metric m : Metric.values()) {
            var s = widgets == null ? null : widgets.get(m.key());
            if (s == null) s = defaults(m);
            ClientConfig.sanitizeWidget(s, defaults(m)); clean.put(m.key(), s);
        }
        widgets = clean;
    }
}
