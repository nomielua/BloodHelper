package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** One instance per chat screen. Moving the input up creates a result row directly underneath it. */
public final class ChatCalculatorPanel {
    private String previous;
    private ChatCalculator.Result result = new ChatCalculator.Result("", ChatCalculator.Error.EMPTY);
    private int originalY = Integer.MIN_VALUE, rowY, width;
    private long copiedUntil;

    public boolean active(EditBox input) {
        return input != null && BloodHelperClient.config().chatCalculator.enabled && ChatCalculator.isExpression(input.getValue());
    }
    private void update(EditBox input) {
        if (!input.getValue().equals(previous)) {
            previous = input.getValue(); result = ChatCalculator.calculate(previous); copiedUntil = 0;
        }
    }
    public void prepare(EditBox input, int screenWidth, int screenHeight, GuiGraphicsExtractor graphics) {
        if (input == null) return;
        if (originalY == Integer.MIN_VALUE) originalY = input.getY();
        if (!active(input)) { input.setY(originalY); return; }
        update(input);
        rowY = Math.max(4, screenHeight - 23);
        width = Math.max(80, screenWidth - 4);
        input.setY(Math.max(2, rowY - 14));
        graphics.fill(2, input.getY() - 2, screenWidth - 2, rowY - 2, 0xB01A1D25);
    }
    public void resized() { originalY = Integer.MIN_VALUE; }
    public void render(EditBox input, GuiGraphicsExtractor g) {
        if (!active(input)) return;
        update(input); g.nextStratum();
        g.fill(2, rowY, width + 2, rowY + 21, 0xEA191D27);
        String message = result.valid() ? "= " + result.value() : error(result.error());
        int controlsWidth = width >= 280 ? 154 : 0;
        String fitted = fit(message, Math.max(20, width - controlsWidth - 12));
        CustomFont.regular().draw(g, fitted, 8, rowY + 6, 10, result.valid() ? 0xFFB8F4CD : 0xFFFFCE8C);
        if (controlsWidth > 0 && result.valid()) {
            button(g, width - 149, rowY + 2, 72, copiedUntil > System.nanoTime()
                    ? tr("Готово", "Copied") : tr("Копировать", "Copy"));
            button(g, width - 73, rowY + 2, 72, tr("Вставить", "Insert"));
        }
    }
    public boolean key(EditBox input, KeyEvent event) {
        if (!active(input)) return false;
        update(input);
        // Enter never reaches ChatScreen's send handler, including for unfinished/invalid input.
        if (event.isConfirmation()) { if (result.valid()) copy(); return true; }
        if (event.isCycleFocus()) { if (result.valid()) insert(input); return true; }
        return false;
    }
    public boolean click(EditBox input, MouseButtonEvent event) {
        if (!active(input) || event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || event.y() < rowY || event.y() >= rowY + 21) return false;
        update(input);
        if (width >= 280 && result.valid()) {
            if (event.x() >= width - 149 && event.x() < width - 77) copy();
            if (event.x() >= width - 73 && event.x() < width - 1) insert(input);
        }
        return true;
    }
    private void insert(EditBox input) { input.setValue(result.value()); input.moveCursorToEnd(false); input.setFocused(true); }
    private void copy() { Minecraft.getInstance().keyboardHandler.setClipboard(result.value()); copiedUntil = System.nanoTime() + 1_500_000_000L; }
    private static void button(GuiGraphicsExtractor g, int x, int y, int width, String label) {
        g.fill(x, y, x + width, y + 17, 0xFF343D50);
        CustomFont.regular().draw(g, label, x + 5, y + 4, 9, 0xFFE7EDF9);
    }
    private static String fit(String text, int width) {
        if (CustomFont.regular().width(text, 10) <= width) return text;
        int end = text.length();
        while (end > 1 && CustomFont.regular().width(text.substring(0, end) + "…", 10) > width) end--;
        return text.substring(0, end) + "…";
    }
    private static String error(ChatCalculator.Error error) {
        return switch (error) {
            case NONE -> "";
            case EMPTY -> tr("Пример: = 64 * 230 · Enter — копировать · Tab — вставить", "Example: = 64 * 230 · Enter copies · Tab inserts");
            case SYNTAX -> tr("Проверь выражение и скобки", "Check the expression and parentheses");
            case DIVISION_BY_ZERO -> tr("Деление на ноль", "Division by zero");
            case TOO_COMPLEX -> tr("Слишком сложное выражение", "Expression is too complex");
            case TOO_LARGE -> tr("Слишком большое число", "Number is too large");
        };
    }
}
