package ru.bloodhelper.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import java.util.List;
import java.util.function.IntConsumer;

/** Modal colour editor in the menu's logical coordinates. All edits preview immediately. */
public final class ThemeColorPicker {
    public static final int X = 224, Y = 82, WIDTH = 352, HEIGHT = 342;
    private static final int SV_X = X + 16, SV_Y = Y + 48, SV_W = 228, SV_H = 176;
    private static final int HUE_Y = Y + 236, HUE_H = 14;
    private final boolean russian;
    private final IntConsumer changed;
    private final Runnable closed;
    private final GuiTextField hex = new GuiTextField(X + 58, Y + 269, 128, 20, "#RRGGBB");
    private final GuiTextField red = channel(Y + 128), green = channel(Y + 162), blue = channel(Y + 196);
    private final List<GuiTextField> fields = List.of(hex, red, green, blue);
    private GuiTextField focused;
    private double hue, saturation, value;
    private int color;
    private boolean syncing;
    private int drag; // 1: saturation/value, 2: hue

    public ThemeColorPicker(int color, boolean russian, IntConsumer changed, Runnable closed) {
        this.russian = russian; this.changed = changed; this.closed = closed;
        hex.setMaxLength(7); hex.setTextSize(12); hex.setFilter(v -> v.matches("#?[0-9a-fA-F]{0,6}"));
        hex.setResponder(v -> { if (!syncing) ThemeColors.parseHex(v).ifPresent(c -> setColor(c, hex)); });
        red.setResponder(v -> applyChannels()); green.setResponder(v -> applyChannels()); blue.setResponder(v -> applyChannels());
        setColor(color, null);
    }
    private static GuiTextField channel(int y) {
        GuiTextField field = new GuiTextField(X + 284, y, 48, 20, "0");
        field.setTextSize(12); field.setMaxLength(3); field.setFilter(v -> v.matches("[0-9]{0,3}"));
        return field;
    }
    private String tr(String ru, String en) { return russian ? ru : en; }
    private void setColor(int next, GuiTextField preserve) {
        color = next | 0xFF000000;
        float[] hsv = ThemeColors.hsv(color);
        // Hue remains adjustable at black/grey; the next SV drag uses that chosen hue.
        if (hsv[1] > .0001f && hsv[2] > .0001f) hue = hsv[0];
        saturation = hsv[1]; value = hsv[2];
        refreshFields(preserve); changed.accept(color);
    }
    private void refreshFields(GuiTextField preserve) {
        syncing = true;
        try {
            if (preserve != hex) hex.setValue(ThemeColors.hex(color));
            if (preserve != red) red.setValue(Integer.toString((color >>> 16) & 255));
            if (preserve != green) green.setValue(Integer.toString((color >>> 8) & 255));
            if (preserve != blue) blue.setValue(Integer.toString(color & 255));
        } finally { syncing = false; }
    }
    private void applyChannels() {
        if (syncing) return;
        try {
            int r = Integer.parseInt(red.getValue()), g = Integer.parseInt(green.getValue()), b = Integer.parseInt(blue.getValue());
            if (r > 255 || g > 255 || b > 255) return;
            setColor(0xFF000000 | r << 16 | g << 8 | b, focused);
        } catch (NumberFormatException ignored) { /* unfinished text is allowed while editing */ }
    }
    public void render(GuiGraphicsExtractor g, double mouseX, double mouseY) {
        g.fill(0, 0, BloodHelperScreen.MENU_WIDTH, BloodHelperScreen.MENU_HEIGHT, 0xB0000000);
        UiDraw.rounded(g, X, Y + 4, WIDTH, HEIGHT, 8, 0x70000000);
        UiDraw.border(g, X, Y, WIDTH, HEIGHT, 8, ThemeColors.surface(0xFF303239), ThemeColors.surface(0xFF9699A4));
        CustomFont.medium().draw(g, tr("Цвет оформления", "Theme colour"), X + 16, Y + 14, 15, 0xFFF2F2F4);
        UiIcons.draw(g, "close", X + WIDTH - 29, Y + 14, 13, 0xFFDDDFE4);
        // A vertical gradient for each two-pixel strip gives an actual continuous HSV plane.
        for (int xx = 0; xx < SV_W; xx += 2) {
            int top = ThemeColors.hsv(hue, xx / (double)(SV_W - 1), 1);
            g.fillGradient(SV_X + xx, SV_Y, SV_X + Math.min(SV_W, xx + 2), SV_Y + SV_H, top, 0xFF000000);
        }
        UiDraw.outline(g, SV_X - 1, SV_Y - 1, SV_W + 2, SV_H + 2, 1, 0xFF656770);
        int markerX = SV_X + (int)Math.round(saturation * (SV_W - 1));
        int markerY = SV_Y + (int)Math.round((1 - value) * (SV_H - 1));
        UiDraw.outline(g, markerX - 4, markerY - 4, 9, 9, 4, 0xFF000000);
        UiDraw.outline(g, markerX - 3, markerY - 3, 7, 7, 3, 0xFFFFFFFF);
        for (int xx = 0; xx < SV_W; xx += 2)
            g.fill(SV_X + xx, HUE_Y, SV_X + Math.min(SV_W, xx + 2), HUE_Y + HUE_H,
                    ThemeColors.hsv(xx / (double)(SV_W - 1), 1, 1));
        int hueX = SV_X + (int)Math.round(hue * (SV_W - 1));
        UiDraw.border(g, hueX - 3, HUE_Y - 3, 7, HUE_H + 6, 2, ThemeColors.hsv(hue, 1, 1), 0xFFFFFFFF);
        UiDraw.rounded(g, X + 260, Y + 48, 76, 44, 4, color);
        label(g, tr("Просмотр", "Preview"), X + 260, Y + 102, 11, 0xFFBFC1C9);
        field(g, red, "R", mouseX, mouseY); field(g, green, "G", mouseX, mouseY); field(g, blue, "B", mouseX, mouseY);
        label(g, "HEX", X + 16, Y + 273, 12, 0xFFD4D5DB);
        input(g, hex, mouseX, mouseY, ThemeColors.parseHex(hex.getValue()).isPresent());
        boolean hover = inside(mouseX, mouseY, X + 218, Y + 264, 118, 30);
        UiDraw.border(g, X + 218, Y + 264, 118, 30, 4, ThemeColors.surface(hover ? 0xFF747783 : 0xFF42454E), ThemeColors.surface(0xFF9699A4));
        String reset = tr("Сбросить", "Reset");
        label(g, reset, X + 218 + (118 - CustomFont.regular().width(reset, 12)) / 2, Y + 271, 12, 0xFFE1E2E7);
        label(g, tr("ЛКМ и перетаскивание — выбор цвета", "Click or drag to pick a colour"), X + 16, Y + 310, 11, 0xFFBABDC5);
        label(g, tr("Esc — закрыть", "Esc — close"), X + 250, Y + 310, 10, 0xFFBABDC5);
    }
    private void field(GuiGraphicsExtractor g, GuiTextField field, String name, double mx, double my) {
        label(g, name, X + 260, field.getY() + 4, 12, 0xFFDDDFE5);
        boolean valid;
        try { valid = Integer.parseInt(field.getValue()) <= 255; } catch (NumberFormatException ignored) { valid = false; }
        input(g, field, mx, my, valid);
    }
    private void input(GuiGraphicsExtractor g, GuiTextField field, double mx, double my, boolean valid) {
        int edge = !valid ? 0xFFE87986 : field == focused ? ThemeColors.icon(0xFFE1E2E6) : ThemeColors.surface(0xFF9699A4);
        UiDraw.border(g, field.getX() - 4, field.getY() - 3, field.getWidth() + 8, field.getHeight() + 6, 3,
                ThemeColors.surface(0xFF181A20), edge);
        field.render(g, (int)mx, (int)my, 0);
    }
    private static void label(GuiGraphicsExtractor g, String text, float x, float y, float size, int argb) {
        CustomFont.regular().draw(g, text, x, y, size, argb);
    }
    private void focus(GuiTextField next) {
        if (focused != null) focused.setFocused(false);
        focused = next;
        if (next != null) next.setFocused(true);
    }
    private void updatePointer(double x, double y) {
        if (drag == 1) {
            saturation = Math.clamp((x - SV_X) / (SV_W - 1), 0, 1);
            value = 1 - Math.clamp((y - SV_Y) / (SV_H - 1), 0, 1);
        } else if (drag == 2) hue = Math.clamp((x - SV_X) / (SV_W - 1), 0, 1);
        color = ThemeColors.hsv(hue, saturation, value);
        refreshFields(null); changed.accept(color);
    }
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return true;
        double x = event.x(), y = event.y();
        if (!inside(x, y, X, Y, WIDTH, HEIGHT) || inside(x, y, X + WIDTH - 38, Y + 5, 32, 30)) { close(); return true; }
        if (inside(x, y, SV_X, SV_Y, SV_W, SV_H)) { focus(null); drag = 1; updatePointer(x, y); return true; }
        if (inside(x, y, SV_X - 4, HUE_Y - 5, SV_W + 8, HUE_H + 10)) { focus(null); drag = 2; updatePointer(x, y); return true; }
        if (inside(x, y, X + 218, Y + 264, 118, 30)) { focus(null); setColor(ThemeColors.defaultAccent(), null); return true; }
        for (GuiTextField field : fields) if (inside(x, y, field.getX() - 4, field.getY() - 3, field.getWidth() + 8, field.getHeight() + 6)) {
            focus(field);
            field.mouseClicked(new MouseButtonEvent(
                    Math.clamp(x, field.getX(), field.getX() + field.getWidth() - .01),
                    Math.clamp(y, field.getY(), field.getY() + field.getHeight() - .01), event.buttonInfo()), doubled);
            return true;
        }
        focus(null); return true;
    }
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag != 0) updatePointer(event.x(), event.y());
        else if (focused != null) focused.mouseDragged(event, dx, dy);
        return true;
    }
    public boolean mouseReleased(MouseButtonEvent event) {
        drag = 0;
        if (focused != null) focused.mouseReleased(event);
        return true;
    }
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) { close(); return true; }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            int current = focused == null ? -1 : fields.indexOf(focused);
            int next = current < 0 ? (event.hasShiftDown() ? fields.size() - 1 : 0)
                    : Math.floorMod(current + (event.hasShiftDown() ? -1 : 1), fields.size());
            focus(fields.get(next)); return true;
        }
        if (focused != null) focused.keyPressed(event);
        return true;
    }
    public boolean charTyped(CharacterEvent event) { if (focused != null) focused.charTyped(event); return true; }
    private void close() { focus(null); drag = 0; closed.run(); }
    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
}
