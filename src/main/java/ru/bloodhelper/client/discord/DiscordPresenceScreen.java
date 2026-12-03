package ru.bloodhelper.client.discord;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.ModuleDetailScreen;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Draft-only editing; Save does not enable the module. No portal/app creation or credential collection. */
public final class DiscordPresenceScreen extends ModuleDetailScreen {
    private final GuiTextField customText = field(128);
    private final List<GuiTextField> fields = List.of(customText);

    public DiscordPresenceScreen(Screen parent) {
        super(parent, "Discord Rich Presence");
        var settings = ru.bloodhelper.client.config.ConfigStore.get().discordPresence;
        customText.setValue(settings.customText);
    }
    private static GuiTextField field(int limit) {
        GuiTextField result = new GuiTextField(0, 0, 100, 24, "");
        result.setMaxLength(limit); result.setTextSize(11); return result;
    }
    private boolean privateMode() { return BloodHelperClient.config().streamer.enabled; }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, "Discord Rich Presence", mx, my);
        if (privateMode()) {
            fields.forEach(field -> field.setFocused(false));
            int y = bodyTop + 10;
            for (String line : wrap(tr("Streamer Mode: присутствие и тексты скрыты. Отключите режим стримера для настройки.",
                    "Streamer Mode: presence and texts are hidden. Turn it off to edit these settings."), panelWidth - 40)) {
                text(g, line, left + 20, y, MUTED); y += 15;
            }
            maximumScroll = 0; footer(g, DiscordPresenceModule.statusText()); return;
        }
        String explanation = tr(
                "В Discord отображаются название BloodHelper и голова игрока. Первая строка — сервер или свой текст; вторая — ник, UID, версия и выбранный трек. Время игры считается с входа в мир. Ник вместе с UID, музыку и таймер можно скрыть в настройках модуля. Откройте Discord на компьютере. Карточка остаётся и в главном меню. Streamer Mode скрывает всю карточку.",
                "Discord shows the BloodHelper name and player head. The first line shows your server or custom text; the second shows your nickname, UID, version and optional song. Session time starts when you join a world. Nickname together with UID, music and the timer can be hidden in the module settings. Open desktop Discord. Presence remains in the main menu. Streamer Mode hides the entire card.");
        List<String> help = wrap(explanation, panelWidth - 40);
        int contentHeight = 112 + help.size() * 15;
        maximumScroll = Math.max(0, contentHeight - (bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        int y = bodyTop - scroll;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            input(g, customText, tr("Свой текст", "Custom text"), y + 4, mx, my, delta);
            int textY = y + 60;
            for (String line : help) { text(g, line, left + 20, textY, MUTED); textY += 15; }
            int buttonY = textY + 10;
            if (buttonY >= bodyTop && buttonY + 21 <= bodyBottom)
                button(g, left + 20, buttonY, Math.min(160, panelWidth - 40), tr("Сохранить", "Save"), mx, my, this::save);
        } finally { g.disableScissor(); }
        scrollbar(g, contentHeight);
        footer(g, tr("Enter — сохранить · Esc — отменить · ", "Enter: save · Esc: cancel · ") + DiscordPresenceModule.statusText());
    }
    private void input(GuiGraphicsExtractor g, GuiTextField field, String label, int y, int mx, int my, float delta) {
        text(g, CustomFont.regular().ellipsize(label, 11, panelWidth - 40), left + 20, y, MUTED);
        UiDraw.border(g, left + 20, y + 16, panelWidth - 40, 27, 5, ThemeColors.surface(0xFF15151C),
                field.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF888898));
        field.setX(left + 27); field.setY(y + 17); field.setWidth(Math.max(1, panelWidth - 54));
        field.render(g, mx, my, delta);
    }
    private void save() {
        if (privateMode()) return;
        var settings = ru.bloodhelper.client.config.ConfigStore.get().discordPresence;
        settings.customText = customText.getValue();
        settings.sanitize(); BloodHelperClient.saveConfig(); onClose();
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        fields.forEach(field -> field.setFocused(false));
        if (!privateMode() && event.y() >= bodyTop && event.y() < bodyBottom)
            for (var field : fields) if (field.mouseClicked(event, doubled)) return true;
        return super.panelMouseClicked(event, doubled);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (privateMode()) return super.keyPressed(event);
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) { save(); return true; }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            int current = -1;
            for (int i = 0; i < fields.size(); i++) if (fields.get(i).isFocused()) current = i;
            fields.forEach(field -> field.setFocused(false));
            var next = fields.get(Math.floorMod(current + (event.hasShiftDown() ? -1 : 1), fields.size()));
            next.setFocused(true);
            if (next.getY() < bodyTop || next.getY() + 24 > bodyBottom) scroll = 0;
            return true;
        }
        for (var field : fields) if (field.keyPressed(event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) {
        if (privateMode()) return false;
        for (var field : fields) if (field.charTyped(event)) return true;
        return super.charTyped(event);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!privateMode()) for (var field : fields) if (field.mouseDragged(event, dx, dy)) return true;
        return super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        for (var field : fields) if (field.mouseReleased(event)) return true;
        return super.panelMouseReleased(event);
    }
}
