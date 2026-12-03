package ru.bloodhelper.client.hud;

import java.util.List;
import ru.bloodhelper.client.config.ClientConfig;

/** One registry for editor labels, anchors, positions and reset behavior. */
public final class HudWidgets {
    public record Widget(String key, String title, ClientConfig.HudPosition position,
                         String alignment, boolean bottom) {}
    /** Notifications can be supplied by independent modules sharing one HUD anchor. */
    public record Activation(boolean enabled, boolean mentionNotifications, boolean cooldownNotifications, boolean groupEnabled, boolean violationNotifications) {
        public Activation(boolean enabled, boolean mentions, boolean cooldowns) { this(enabled, mentions, cooldowns, false, false); }
        public Activation(boolean enabled, boolean mentions, boolean cooldowns, boolean group) { this(enabled, mentions, cooldowns, group, false); }
    }
    private HudWidgets() {}
    public static boolean enabled(String key, ClientConfig c) {
        if (key != null && key.startsWith("generalHud.")) return c.generalHud.enabled && c.generalHud.widgets.containsKey(key.substring(11)) && c.generalHud.widgets.get(key.substring(11)).enabled;
        return switch (owner(key)) {
            case "staffStatus" -> c.staffWorkspace.status;
            case "reachDisplay" -> c.reachDisplay.enabled;
            case "comboCounter" -> c.comboCounter.enabled;
            case "saturation" -> c.saturation.enabled;
            case "blastLeggings" -> c.combatHud.enabled && c.combatHud.blastLeggings.enabled;
            case "cooldowns" -> c.cooldowns.enabled; case "pvp" -> c.pvpTimerEnabled(); case "music" -> c.music.enabled;
            case "armor" -> c.armor.enabled; case "itemCounter" -> c.itemCounter.enabled;
            case "notifications" -> c.notifications.enabled || FeatureAlerts.enabled(c); case "effects" -> c.effects.enabled;
            case "sizeTimer" -> c.sizeTimer.enabled;
            case "watermark" -> c.watermark.enabled; case "performance" -> c.performance.enabled; case "session" -> c.session.enabled; case "spectatorTimer" -> c.spectatorTimer.enabled; case "staffStats" -> c.staffStats.enabled; case "waypoints" -> c.waypoints.enabled;
            case "cps" -> c.cps.enabled;
            default -> false;
        };
    }
    public static void setEnabled(String key, ClientConfig c, boolean enabled) {
        if (key != null && key.startsWith("generalHud.") && c.generalHud.widgets.containsKey(key.substring(11))) {
            c.generalHud.widgets.get(key.substring(11)).enabled = enabled; if (enabled) c.generalHud.enabled = true; return;
        }
        switch (owner(key)) {
            case "staffStatus" -> c.staffWorkspace.status = enabled;
            case "reachDisplay" -> c.reachDisplay.enabled = enabled;
            case "comboCounter" -> c.comboCounter.enabled = enabled;
            case "saturation" -> c.saturation.enabled = enabled;
            case "blastLeggings" -> { c.combatHud.blastLeggings.enabled = enabled; if (enabled) c.combatHud.enabled = true; }
            case "cooldowns" -> c.cooldowns.enabled = enabled; case "pvp" -> { c.pvp.enabled = enabled; if (enabled) c.combatHud.enabled = true; } case "music" -> c.music.enabled = enabled;
            case "armor" -> c.armor.enabled = enabled; case "itemCounter" -> c.itemCounter.enabled = enabled;
            case "notifications" -> {
                c.notifications.enabled = enabled;
                if (!enabled) {
                    c.chatMentions.notification = false;
                    c.cooldownReady.notify = false;
                    c.chatViolations.notification = false;
                }
            }
            case "effects" -> c.effects.enabled = enabled;
            case "sizeTimer" -> c.sizeTimer.enabled = enabled;
            case "watermark" -> c.watermark.enabled = enabled; case "performance" -> c.performance.enabled = enabled; case "session" -> c.session.enabled = enabled; case "spectatorTimer" -> c.spectatorTimer.enabled = enabled; case "staffStats" -> c.staffStats.enabled = enabled; case "waypoints" -> c.waypoints.enabled = enabled;
            case "cps" -> c.cps.enabled = enabled;
            default -> { }
        }
    }
    public static Activation activation(String key, ClientConfig c) {
        if (key.startsWith("generalHud.") && c.generalHud.widgets.containsKey(key.substring(11)))
            return new Activation(c.generalHud.widgets.get(key.substring(11)).enabled, false, false, c.generalHud.enabled);
        return "notifications".equals(owner(key))
                ? new Activation(c.notifications.enabled, c.chatMentions.notification, c.cooldownReady.notify, false, c.chatViolations.notification)
                : new Activation(enabled(key, c), false, false);
    }
    public static void restoreActivation(String key, ClientConfig c, Activation state) {
        setEnabled(key, c, state.enabled);
        if (key.startsWith("generalHud.")) c.generalHud.enabled = state.groupEnabled;
        if ("notifications".equals(owner(key))) {
            c.chatMentions.notification = state.mentionNotifications;
            c.cooldownReady.notify = state.cooldownNotifications;
            c.chatViolations.notification = state.violationNotifications;
        }
    }
    public static String owner(String key) {
        if (key == null) return "";
        int dot = key.indexOf('.'); return dot < 0 ? key : key.substring(0, dot);
    }
    public static List<Widget> all(ClientConfig c) {
        var result = new java.util.ArrayList<>(List.of(
                widget("blastLeggings", HudStyle.tr(c, "Взрывоустойчивые поножи", "Blast Protection leggings"), c.combatHud.blastLeggings),
                new Widget("cooldowns", HudStyle.tr(c, "Перезарядки", "Cooldowns"), c.cooldowns.position, c.cooldowns.alignment, c.cooldowns.bottom),
                new Widget("pvp", HudStyle.tr(c, "Таймер PvP", "PvP Timer"), c.pvp.position, c.pvp.alignment, c.pvp.bottom),
                new Widget("music", "Dynamic Island", c.music.position, "CENTER", false),
                widget("notifications", HudStyle.tr(c, "Уведомления", "Notifications"), c.notifications),
                widget("effects", HudStyle.tr(c, "Эффекты", "Effects"), c.effects),


                widget("session", HudStyle.tr(c, "Статистика сессии", "Session Stats"), c.session),
                widget("cps", "CPS", c.cps),
                widget("sizeTimer", HudStyle.tr(c, "Таймер размера", "Size timer"), c.sizeTimer),
                widget("waypoints", HudStyle.tr(c, "Метки", "Waypoints"), c.waypoints)));
        if("SEPARATE".equals(c.performance.layout)) {
            for(String key:java.util.List.of("fps","ping","frame","graph")){
                boolean visible=switch(key){case "fps"->c.performance.showFps;case "ping"->c.performance.showPing;case "frame"->c.performance.showFrameTime;default->c.performance.showGraph;};
                if(visible)result.add(new Widget("performance."+key,HudStyle.tr(c,"Производительность","Performance")+" · "+switch(key){case "fps"->"FPS";case "ping"->HudStyle.tr(c,"Пинг","Ping");case "frame"->HudStyle.tr(c,"Время кадра","Frame time");default->HudStyle.tr(c,"График","Graph");},c.performance.partPosition(key),"LEFT",false));
            }
        }else result.add(widget("performance",HudStyle.tr(c,"Производительность","Performance"),c.performance));
        if ("SEPARATE".equals(c.watermark.layout)) {
            for (var kind : WatermarkText.Kind.values()) {
                String key = kind.name().toLowerCase(java.util.Locale.ROOT);
                boolean visible = switch (kind) {
                    case BRAND -> c.hudTitle("watermark") && !c.watermark.text.isEmpty();
                    case FPS -> c.watermark.showFps;
                    case PING -> c.watermark.showPing;
                    case SERVER -> c.watermark.showServer;
                    case COORDINATES -> c.watermark.showCoordinates;
                    case CLOCK -> c.watermark.showClock;
                    case SESSION -> c.watermark.showSession;
                    case ONLINE -> c.watermark.showOnline;
                };
                if (visible) result.add(new Widget("watermark." + key, HudStyle.tr(c, "Ватермарк", "Watermark") + " · " + switch (kind) {
                    case BRAND -> "BloodHelper"; case FPS -> "FPS"; case PING -> HudStyle.tr(c,"Пинг","Ping");
                    case SERVER -> HudStyle.tr(c,"Сервер","Server"); case COORDINATES -> HudStyle.tr(c,"Координаты","Coordinates");
                    case CLOCK -> HudStyle.tr(c,"Часы","Clock"); case SESSION -> HudStyle.tr(c,"Сессия","Session");
                    case ONLINE -> HudStyle.tr(c,"Онлайн","Online");
                }, c.watermark.partPosition(key), "LEFT", false));
            }
        } else result.add(widget("watermark", HudStyle.tr(c, "Ватермарк", "Watermark"), c.watermark));
        if ("SEPARATE".equals(c.armor.layout)) {
            String[] slots = {"head", "chest", "legs", "feet"};
            String[] ru = {"Шлем", "Нагрудник", "Поножи", "Ботинки"};
            String[] en = {"Helmet", "Chestplate", "Leggings", "Boots"};
            for (int i = 0; i < slots.length; i++) result.add(new Widget("armor." + slots[i],
                    HudStyle.tr(c, ru[i], en[i]), c.armor.partPosition(slots[i]), "LEFT", false));
        } else result.add(widget("armor", HudStyle.tr(c, "Броня", "Armor HUD"), c.armor));
        if ("SEPARATE".equals(c.itemCounter.layout)) {
            for (String id : c.itemCounter.items) result.add(new Widget("itemCounter." + id,
                    HudStyle.tr(c, "Предмет", "Item") + " · " + id,
                    c.itemCounter.partPosition(id), "LEFT", false));
        } else result.add(widget("itemCounter", HudStyle.tr(c, "Счётчик предметов", "Item Counter"), c.itemCounter));
        for (var m : ru.bloodhelper.client.config.GeneralHudSettings.Metric.values()) result.add(widget("generalHud." + m.key(), HudStyle.tr(c, m.ru, m.en), c.generalHud.get(m)));
        result.add(widget("comboCounter", HudStyle.tr(c, "Счётчик комбо", "Combo counter"), c.comboCounter));
        return List.copyOf(result);
    }
    public static Widget get(String key, ClientConfig c) {
        return all(c).stream().filter(w -> w.key.equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown HUD widget: " + key));
    }
    private static Widget widget(String key, String title, ClientConfig.WidgetSettings c) {
        return new Widget(key, title, c.position, c.alignment, c.bottom);
    }
    public static void reset(ClientConfig c) {
        ClientConfig d = new ClientConfig();
        c.staffWorkspace.statusPosition = d.staffWorkspace.statusPosition;
        for (var m : ru.bloodhelper.client.config.GeneralHudSettings.Metric.values()) reset(c.generalHud.get(m), d.generalHud.get(m));
        reset(c.reachDisplay, d.reachDisplay); reset(c.comboCounter, d.comboCounter); reset(c.saturation, d.saturation);
        reset(c.combatHud.blastLeggings, d.combatHud.blastLeggings);
        c.cooldowns.position = d.cooldowns.position; c.cooldowns.alignment = d.cooldowns.alignment; c.cooldowns.bottom = d.cooldowns.bottom;
        c.pvp.position = d.pvp.position; c.pvp.alignment = d.pvp.alignment; c.pvp.bottom = d.pvp.bottom;
        c.music.position = d.music.position;
        reset(c.armor, d.armor); reset(c.itemCounter, d.itemCounter); reset(c.notifications, d.notifications);
        reset(c.spectatorTimer, d.spectatorTimer); reset(c.staffStats, d.staffStats);
        c.performance.parts.clear();
        reset(c.performance, d.performance); reset(c.session, d.session);
        reset(c.effects, d.effects);
        reset(c.watermark, d.watermark);
        reset(c.waypoints, d.waypoints); reset(c.sizeTimer, d.sizeTimer);
        c.armor.parts.clear(); c.itemCounter.parts.clear(); c.watermark.parts.clear();
    }
    private static void reset(ClientConfig.WidgetSettings c, ClientConfig.WidgetSettings d) {
        c.position = d.position; c.alignment = d.alignment; c.bottom = d.bottom;
    }
}
