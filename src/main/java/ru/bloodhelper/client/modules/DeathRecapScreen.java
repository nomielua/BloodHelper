package ru.bloodhelper.client.modules;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.UiLanguage;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.ThemeColors;
import net.minecraft.network.chat.Component;

import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class DeathRecapScreen extends ModuleDetailScreen {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM  HH:mm:ss").withZone(ZoneId.systemDefault());
    private int selected;
    private boolean timelineView;
    private List<CombatTimelineRecorder.Event> cachedTimeline;
    private List<TimelineRow> cachedRows = List.of();
    private String cachedLanguage;
    private Object languageTables;
    private record TimelineRow(String time, String description, CombatTimelineRecorder.Kind kind) {}
    @Override protected int preferredPanelHeight() { return DeathRecapModule.history().isEmpty() ? 174 : 410; }
    public DeathRecapScreen(Screen parent) { super(parent, tr("Последние смерти", "Death Recap")); }
    public void showTimeline() { timelineView = true; scroll = 0; }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        frame(g, tr("Последние смерти", "Death Recap"), mouseX, mouseY);
        List<DeathRecapModule.Snapshot> history = DeathRecapModule.history();
        selected = Math.clamp(selected, 0, Math.max(0, history.size() - 1));
        button(g, left + panelWidth - 104, top + 47, 90, tr("Очистить", "Clear"), mouseX, mouseY,
                () -> { DeathRecapModule.clear(); selected = 0; scroll = 0; timelineView = false; });
        if (history.size() > 1) {
            button(g, left + 14, top + 47, 26, "‹", mouseX, mouseY,
                    () -> { selected = Math.max(0, selected - 1); scroll = 0; });
            button(g, left + 46, top + 47, 26, "›", mouseX, mouseY,
                    () -> { selected = Math.min(history.size() - 1, selected + 1); scroll = 0; });
            text(g, (selected + 1) + " / " + history.size(), left + 82, top + 52, MUTED);
        }
        if (!history.isEmpty()) {
            int navigationEnd = history.size() > 1 ? 154 : 14;
            int tabWidth = Math.min(180, panelWidth - navigationEnd - 114);
            if (tabWidth > 24) button(g, left + navigationEnd, top + 47, tabWidth,
                    timelineView ? tr("Обзор смерти", "Death overview") : tr("Хронология боя", "Combat Timeline"),
                    mouseX, mouseY, () -> { timelineView = !timelineView; scroll = 0; });
        }
        bodyTop = top + 80;
        if (!history.isEmpty()) {
            var selectedDeath = history.get(selected);
            boolean canMark = WaypointsModule.canMarkDeath(selectedDeath);
            boolean hasImage = selectedDeath.screenshotFile() != null;
            int firstWidth = Math.min(170, canMark && hasImage ? (panelWidth - 36) / 2 : panelWidth - 28);
            if (canMark) button(g, left + 14, top + 76, firstWidth, tr("Метка места смерти", "Mark death location"),
                    mouseX, mouseY, () -> WaypointsModule.markDeath(selectedDeath, this));
            if (hasImage) button(g, left + 14 + (canMark ? firstWidth + 8 : 0), top + 76,
                    Math.min(170, canMark ? panelWidth - 36 - firstWidth : panelWidth - 28),
                    tr("Скриншот смерти", "View screenshot"), mouseX, mouseY,
                    () -> DeathScreenshotModule.openScreenshot(this, selectedDeath.screenshotFile()));
            if (canMark || hasImage) bodyTop = top + 106;
        }
        var config = BloodHelperClient.config().deathRecap;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        int contentHeight;
        try {
            int y = bodyTop - scroll;
            if (history.isEmpty()) {
                List<String> explanation = wrap(config.enabled
                        ? tr("После твоей смерти здесь появятся место, броня и эффекты перед смертью.",
                        "After your death, this view will show the location, armor and effects observed before it.")
                        : tr("Включи модуль, чтобы сохранять свои смерти в этой сессии.",
                        "Enable this module to record your deaths during this session."), panelWidth - 40);
                for (String line : explanation) { text(g, line, left + 20, y + 12, MUTED); y += 15; }
                contentHeight = explanation.size() * 15 + 24;
            } else {
                var snapshot = history.get(selected);
                CustomFont.medium().draw(g, DATE.format(snapshot.time()), left + 20, y, 12, TEXT);
                y += 24;
                if (timelineView) {
                    y = timeline(g, snapshot.timeline(), y);
                    contentHeight = y - bodyTop + scroll + 10;
                } else {
                    if (snapshot.deathMessage() != null && !StreamerMode.hideChat() && !StreamerMode.hideNickname()) {
                        for (String line : wrap(UiLanguage.text(snapshot.deathMessage()), panelWidth - 40)) {
                            text(g, line, left + 20, y, MUTED); y += 15;
                        }
                        y += 10;
                    }
                    if (config.showCoordinates && !StreamerMode.hideCoordinates()) {
                        text(g, "X " + snapshot.x() + "   Y " + snapshot.y() + "   Z " + snapshot.z(), left + 20, y, TEXT);
                        y += 18;
                        text(g, CustomFont.regular().ellipsize(dimension(snapshot.dimension()), 11, panelWidth - 40), left + 20, y, MUTED);
                        y += 27;
                    }
                    if (config.showArmor) {
                        CustomFont.medium().draw(g, tr("Броня перед смертью", "Armor before death"), left + 20, y, 11, TEXT);
                        y += 19;
                        for (var piece : snapshot.armor()) {
                            if (!piece.item().isEmpty()) g.item(piece.item(), left + 20, y);
                            String name = piece.item().isEmpty() ? slot(piece.slot().getName()) + " — " + tr("пусто", "empty")
                                    : UiLanguage.text(piece.item().getHoverName());
                            String condition = piece.item().isEmpty() ? "" : piece.durability().display("PERCENT");
                            float valueWidth = CustomFont.medium().width(condition, 11);
                            name = CustomFont.regular().ellipsize(name, 11, Math.max(0, panelWidth - 84 - valueWidth));
                            text(g, name, left + 44, y + 3, piece.item().isEmpty() ? MUTED : TEXT);
                            CustomFont.medium().draw(g, condition, left + panelWidth - 22 - valueWidth, y + 3, 11,
                                    piece.durability().low(20) ? 0xFFE28588 : MUTED);
                            y += 23;
                        }
                        y += 10;
                    }
                    if (config.showEffects) {
                        CustomFont.medium().draw(g, tr("Эффекты перед смертью", "Effects before death"), left + 20, y, 11, TEXT);
                        y += 21;
                        if (snapshot.effects().isEmpty()) { text(g, tr("Нет эффектов", "No effects"), left + 20, y, MUTED); y += 18; }
                        for (var effect : snapshot.effects()) {
                            String duration = ru.bloodhelper.client.hud.EffectTime.format(effect.ticks(),effect.infinite());
                            String name = UiLanguage.text(effect.name()) + (effect.level() > 1 ? " " + effect.level() : "");
                            float durationWidth = CustomFont.regular().width(duration, 11);
                            text(g, CustomFont.regular().ellipsize(name, 11, Math.max(0, panelWidth - 62 - durationWidth)), left + 20, y, TEXT);
                            text(g, duration, (int)(left + panelWidth - 22 - durationWidth), y, MUTED);
                            y += 19;
                        }
                    }
                    contentHeight = y - bodyTop + scroll + 10;
                }
            }
        } finally { g.disableScissor(); }
        scrollbar(g, contentHeight);
        footer(g, timelineView ? tr("Наблюдения клиента · 2 HP = 1 сердце · Без определения источника урона",
                        "Client observations · 2 HP = 1 heart · No inferred damage source")
                : tr("Экипировка и эффекты с последнего живого тика · Только текущая сессия",
                "Equipment and effects from the last living tick · Current session only"));
    }

    private int timeline(GuiGraphicsExtractor g, List<CombatTimelineRecorder.Event> events, int y) {
        CustomFont.medium().draw(g, tr("Хронология боя", "Combat Timeline"), left + 20, y, 12, TEXT);
        y += 24;
        if (events.isEmpty()) {
            for (String line : wrap(tr("Для этой смерти хронология не записана. Включи её в настройках Death Recap до боя.",
                    "No timeline was recorded for this death. Enable it in Death Recap before combat."), panelWidth - 40)) {
                text(g, line, left + 20, y, MUTED); y += 16;
            }
            return y + 10;
        }
        text(g, tr("Секунды до смерти", "Seconds before death"), left + 20, y, MUTED);
        y += 22;
        String language = BloodHelperClient.config().language;
        Object tables = UiLanguage.cacheToken();
        if (cachedTimeline != events || !java.util.Objects.equals(cachedLanguage, language) || languageTables != tables) {
            cachedTimeline = events; cachedLanguage = language; languageTables = tables;
            cachedRows = events.stream().map(event -> new TimelineRow(event.beforeDeathMillis() == 0 ? "0.0"
                    : "−" + number(event.beforeDeathMillis() / 1_000.0), describe(event), event.kind())).toList();
        }
        int index = 0;
        for (var row : cachedRows) {
            // The scrollable list can contain 100 events; only visible rows submit draw work.
            if (y + 31 >= bodyTop && y < bodyBottom) {
                if ((index & 1) == 0) UiDraw.rounded(g, left + 14, y, panelWidth - 30, 31, 5,
                        ThemeColors.surface(0x593B353B));
                UiDraw.rounded(g, left + 76, y + 7, 3, 17, 1,
                        ThemeColors.surface(row.kind() == CombatTimelineRecorder.Kind.DEATH ? 0xFFD15866 : 0xFF77727C));
                CustomFont.regular().draw(g, row.time(), left + 68 - CustomFont.regular().width(row.time(), 10), y + 10, 10, MUTED);
                text(g, CustomFont.regular().ellipsize(row.description(), 11, Math.max(1, panelWidth - 115)), left + 89, y + 9, TEXT);
            }
            y += 34; index++;
        }
        return y + 8;
    }

    private static String describe(CombatTimelineRecorder.Event event) {
        String effect = event.effectKey().isEmpty() ? "" : UiLanguage.text(Component.translatable(event.effectKey()));
        return switch (event.kind()) {
            case HEALTH_LOSS -> tr("Здоровье", "Health") + "  −" + number(event.before() - event.after())
                    + " HP   ·   " + number(event.before()) + " → " + number(event.after());
            case HEALTH_GAIN -> tr("Восстановление", "Health restored") + "  +" + number(event.after() - event.before())
                    + " HP   ·   " + number(event.before()) + " → " + number(event.after());
            case ABSORPTION_LOSS -> tr("Поглощение", "Absorption") + "  −" + number(event.before() - event.after()) + " HP";
            case ABSORPTION_GAIN -> tr("Поглощение", "Absorption") + "  +" + number(event.after() - event.before()) + " HP";
            case EFFECT_GAIN -> tr("Получен эффект: ", "Effect gained: ") + effect + level(event.afterLevel());
            case EFFECT_LOSS -> (event.observedExpiry() ? tr("Таймер эффекта истёк: ", "Effect timer elapsed: ")
                    : tr("Эффект больше не действует: ", "Effect no longer active: ")) + effect + level(event.beforeLevel());
            case EFFECT_LEVEL -> effect + "  " + event.beforeLevel() + " → " + event.afterLevel();
            case TOTEM -> tr("Сработал тотем", "Totem activated");
            case DEATH -> tr("Смерть", "Death");
        };
    }
    private static String level(int level) { return level > 1 ? " " + level : ""; }
    private static String number(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private static String slot(String name) {
        return switch (name) {
            case "head" -> tr("Шлем", "Helmet");
            case "chest" -> tr("Нагрудник", "Chestplate");
            case "legs" -> tr("Поножи", "Leggings");
            case "feet" -> tr("Ботинки", "Boots");
            default -> name;
        };
    }
    private static String dimension(String value) {
        return switch (value) {
            case "minecraft:overworld" -> tr("Верхний мир", "Overworld");
            case "minecraft:the_nether" -> tr("Незер", "Nether");
            case "minecraft:the_end" -> tr("Энд", "The End");
            default -> value;
        };
    }
}
