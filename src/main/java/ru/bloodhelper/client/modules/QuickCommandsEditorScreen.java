package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.config.QuickCommandsSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.LiquidGlass;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Editing is local; saving settings never sends a command or a chat message. */
public final class QuickCommandsEditorScreen extends Screen implements ru.bloodhelper.client.gui.BackgroundMenuScreen {
    private final Screen parent;
    private final GuiTextField[] fields = new GuiTextField[8];
    private float scale = 1;
    private int left, top;
    private static final int PANEL_WIDTH = 568, PANEL_HEIGHT = 356;
    private static final String[] RU_POSITION = {"Сверху", "Справа", "Снизу", "Слева"};
    private static final String[] EN_POSITION = {"Top", "Right", "Bottom", "Left"};

    public QuickCommandsEditorScreen(Screen parent) {
        super(Component.literal("Quick Commands"));
        this.parent = parent;
        var settings = BloodHelperClient.config().quickCommands;
        settings.sanitize();
        for (int i = 0; i < 4; i++) {
            var slot = settings.slots[i];
            fields[i * 2] = input(32, 90 + 52 * i, 312, slot.value, 256);
            fields[i * 2 + 1] = input(370, 90 + 52 * i, 166, slot.label, 28);
        }
        fields[0].setFocused(true);
    }

    private static GuiTextField input(int x, int y, int width, String value, int limit) {
        var field = new GuiTextField(x, y, width, 24, "");
        field.setTextSize(12); field.setMaxLength(limit); field.setValue(value);
        return field;
    }
    @Override protected void init() {
        // Gui.setScreen stops SDL input after construction, including when returning to this instance.
        for (var field : fields) field.setFocused(field.isFocused() && !StreamerMode.hideChat());
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        if (minecraft.level == null) extractPanorama(g, delta);
        ru.bloodhelper.client.gui.MenuBackdrop.render(g);
        minecraft.gui.hud.extractDeferredSubtitles();
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        scale = Math.min(.70f, Math.min((width - 16f) / PANEL_WIDTH, (height - 16f) / PANEL_HEIGHT));
        left = Math.round((width - PANEL_WIDTH * scale) / 2); top = Math.round((height - PANEL_HEIGHT * scale) / 2);
        int mx = (int)((mouseX - left) / scale), my = (int)((mouseY - top) / scale);
        g.fill(0, 0, width, height, 0xA0090A0C);
        g.pose().pushMatrix();
        try {
            g.pose().translate(left, top); g.pose().scale(scale, scale);
            LiquidGlass.surfaceMenu(g, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 15, ThemeColors.surface(0xF71B1B22), BloodHelperClient.config());
            text(g, "Quick Commands", 24, 18, 18, 0xFFF1F1F5);
            text(g, tr("Четыре действия в круговом меню · ", "Four actions in the wheel · ") + QuickCommandsModule.bindingName(),
                    24, 43, 11, 0xFFAAAAB5);
            if (StreamerMode.hideChat()) {
                for (var field : fields) field.setFocused(false);
                text(g, "Streamer Mode", 24, 94, 17, 0xFFF1F1F5);
                text(g, tr("Тексты действий скрыты вместе с чатом.", "Shortcut texts are hidden along with chat."), 24, 126, 12, 0xFFBABAC4);
                text(g, tr("Для редактирования отключи скрытие чата в Streamer Mode.", "Turn off Hide chat in Streamer Mode to edit these shortcuts."), 24, 148, 12, 0xFFBABAC4);
                button(g, 426, 312, 118, tr("Назад", "Back"), mx, my, false);
                return;
            }
            for (int i = 0; i < 4; i++) {
                int y = 72 + i * 52;
                String position = (i + 1) + "  " + tr(RU_POSITION[i], EN_POSITION[i]);
                text(g, position, 24, y, 10, ThemeColors.text(0xFFBABAC4));
                var parsed = QuickCommandAction.parse(fields[i * 2].getValue());
                String kind = parsed.isEmpty() ? tr("Пустой слот", "Empty slot") : parsed.get().command() ? tr("Команда", "Command") : tr("Сообщение в чат", "Chat message");
                text(g, kind, 150, y, 10, 0xFF9999A6);
                text(g, tr("Подпись (необязательно)", "Label (optional)"), 362, y, 10, 0xFF9999A6);
                for (int j = 0; j < 2; j++) {
                    var field = fields[i * 2 + j];
                    field.setHint(j == 1 ? tr("Как показать в круге", "Name in the wheel") : tr("Текст или /команда", "Text or /command"));
                    UiDraw.border(g, field.getX() - 8, field.getY() - 2, field.getWidth() + 16, 28, 6,
                            ThemeColors.surface(0xEF101018), field.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF90909B));
                    field.render(g, mx, my, delta);
                }
            }
            text(g, tr("GG → в чат. /spawn → команда. Пустые слоты неактивны.", "GG → chat. /spawn → command. Empty slots are disabled."), 24, 287, 11, 0xFFAAAAB5);
            button(g, 322, 312, 96, tr("Отмена", "Cancel"), mx, my, false);
            button(g, 426, 312, 118, tr("Сохранить", "Save"), mx, my, true);
        } finally { g.pose().popMatrix(); }
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int mx, int my, boolean primary) {
        boolean hover = inside(mx, my, x, y, w, 28);
        int fill = primary ? UiDraw.blend(ThemeColors.accent(), 0xFFFFFF, hover ? .15 : 0)
                : ThemeColors.surface(hover ? 0xFF70707A : 0xFF444450);
        UiDraw.rounded(g, x, y, w, 28, 7, fill);
        float textX = x + (w - CustomFont.medium().width(label, 12)) / 2;
        if (primary) {
            // Accent-coloured text on a solid accent button loses contrast.
            // Use whichever neutral foreground contrasts more with this fill.
            double luminance = .2126 * linear((fill >>> 16) & 255)
                    + .7152 * linear((fill >>> 8) & 255) + .0722 * linear(fill & 255);
            CustomFont.medium().drawRaw(g, label, textX, y + 7, 12,
                    luminance > .179 ? 0xFF000000 : 0xFFFFFFFF);
        } else text(g, label, textX, y + 7, 12, 0xFFFFFFFF);
    }
    private static double linear(int channel) {
        double value = channel / 255.;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }
    private static void text(GuiGraphicsExtractor g, String value, float x, float y, float size, int color) {
        CustomFont.medium().draw(g, value, x, y, size, color);
    }
    private static boolean inside(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private MouseButtonEvent local(MouseButtonEvent e) { return new MouseButtonEvent((e.x() - left) / scale, (e.y() - top) / scale, e.buttonInfo()); }

    private void save() {
        if (StreamerMode.hideChat()) return;
        var settings = BloodHelperClient.config().quickCommands;
        settings.sanitize();
        for (int i = 0; i < 4; i++) settings.slots[i] = new QuickCommandsSettings.Slot(fields[i * 2 + 1].getValue(), fields[i * 2].getValue());
        settings.sanitize(); ConfigStore.requestSave(); onClose();
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        var e = local(event);
        if (StreamerMode.hideChat()) {
            if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && inside(e.x(), e.y(), 426, 312, 118, 28)) onClose();
            return true;
        }
        boolean used = false;
        for (var field : fields) used |= field.mouseClicked(e, doubled);
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            if (inside(e.x(), e.y(), 426, 312, 118, 28)) { save(); return true; }
            if (inside(e.x(), e.y(), 322, 312, 96, 28)) { onClose(); return true; }
        }
        return used || super.mouseClicked(event, doubled);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (StreamerMode.hideChat()) return true;
        for (var field : fields) if (field.mouseDragged(local(event), dx / scale, dy / scale)) return true;
        return false;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (StreamerMode.hideChat()) return true;
        boolean used = false;
        for (var field : fields) used |= field.mouseReleased(local(event));
        return used;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (StreamerMode.hideChat()) {
            if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose();
            return true;
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            int selected = 0;
            for (int i = 0; i < fields.length; i++) if (fields[i].isFocused()) selected = i;
            int next = Math.floorMod(selected + (event.hasShiftDown() ? -1 : 1), fields.length);
            for (int i = 0; i < fields.length; i++) fields[i].setFocused(i == next);
            return true;
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) { save(); return true; }
        for (var field : fields) if (field.keyPressed(event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) {
        if (StreamerMode.hideChat()) return true;
        for (var field : fields) if (field.charTyped(event)) return true;
        return super.charTyped(event);
    }
}
