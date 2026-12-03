package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.NotificationSoundSettings;
import ru.bloodhelper.client.config.NotificationSoundSettings.Event;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.hud.NotificationSounds;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Event rows with explicit mute, sound selection, volume and an on-demand audition. */
public final class NotificationSoundSettingsScreen extends ModuleDetailScreen {
    public NotificationSoundSettingsScreen(Screen parent) { super(parent, tr("Звуки уведомлений", "Notification sounds")); }
    @Override protected int preferredPanelWidth() { return 600; }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Звуки уведомлений", "Notification sounds"), mx, my);
        var settings = BloodHelperClient.config().notificationSounds;
        button(g, left + 14, bodyTop, 116, settings.enabled ? tr("Включено", "Enabled") : tr("Выключено", "Disabled"), mx, my,
                () -> { settings.enabled = !settings.enabled; save(); });
        text(g, CustomFont.regular().ellipsize(tr("Общая громкость игры сохраняется", "Game master volume stays unchanged"), 11, panelWidth - 158),
                left + 143, bodyTop + 6, MUTED);
        bodyTop += 32;
        scrollbar(g, Event.values().length * 68);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            int index = 0;
            for (Event event : Event.values()) {
                int y = bodyTop + index++ * 68 - scroll;
                if (y + 64 < bodyTop || y >= bodyBottom) continue;
                var choice = settings.choice(event);
                text(g, CustomFont.medium().ellipsize(eventName(event), 11, panelWidth - 30), left + 15, y + 3, TEXT);
                if (y + 22 < bodyTop || y + 43 > bodyBottom) continue;
                int usable = panelWidth - 28;
                int soundWidth = Math.max(30, (usable - 174) / 2);
                int muteWidth = Math.max(30, usable - soundWidth - 174);
                button(g, left + 14, y + 22, soundWidth, soundName(choice.sound), mx, my, () -> {
                    choice.sound = NotificationSoundSettings.SOUNDS.get((NotificationSoundSettings.SOUNDS.indexOf(choice.sound) + 1) % NotificationSoundSettings.SOUNDS.size()); save();
                });
                int x = left + 20 + soundWidth;
                button(g, x, y + 22, muteWidth, choice.silent ? tr("Без звука", "Silent") : tr("Со звуком", "Sound on"), mx, my,
                        () -> { choice.silent = !choice.silent; save(); });
                x += muteWidth + 6;
                button(g, x, y + 22, 25, "−", mx, my, () -> { choice.volume = Math.max(0, choice.volume - 5); save(); });
                text(g, choice.volume + "%", x + 31, y + 28, MUTED);
                button(g, x + 69, y + 22, 25, "+", mx, my, () -> { choice.volume = Math.min(100, choice.volume + 5); save(); });
                button(g, x + 100, y + 22, 56, tr("▶ Тест", "▶ Test"), mx, my, () -> NotificationSounds.preview(minecraft, event));
            }
        } finally { g.disableScissor(); }
        footer(g, tr("Громкость 0% и «Без звука» выключают выбранное событие", "0% volume and Silent mute the selected event"));
    }
    public static String eventName(Event event) {
        return switch (event) {
            case INVENTORY -> tr("Общее уведомление / пример", "General notification / example");
            case ARMOR -> tr("Прочность брони", "Armor durability");
            case ITEM -> tr("Мало предметов", "Low item count");
            case EFFECT -> tr("Эффекты", "Potion effects");
            case REMINDER -> tr("Напоминание стаффа", "Staff reminder");
            case COMMAND_RESULT -> tr("Результат команды", "Command result");
            case PLAYER_RETURN -> tr("Возвращение игрока", "Player return");
            case CHAT_MENTION -> tr("Упоминание в чате", "Chat mention");
            case CHAT_VIOLATION -> tr("Совпадение в чате стаффа", "Staff chat match");
            case COOLDOWN_READY -> tr("Перезарядка завершена", "Cooldown ready");
            case STAFF_CHECK -> tr("Событие проверки", "Player check event");
        };
    }
    private static String soundName(String id) {
        int index = NotificationSoundSettings.SOUNDS.indexOf(id);
        return switch (index) {
            case 1 -> tr("Короткая нота", "Pling"); case 2 -> tr("Колокольчик", "Bell");
            case 3 -> tr("Опыт", "Experience"); case 4 -> tr("Аметист", "Amethyst");
            case 5 -> tr("Перезвон", "Chime"); case 6 -> tr("Новый уровень", "Level up");
            case 7 -> tr("Арфа", "Harp"); default -> tr("Щелчок", "Click");
        };
    }
    private static void save() { BloodHelperClient.saveConfig(); }
}
