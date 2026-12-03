package ru.bloodhelper.client.modules;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import ru.bloodhelper.client.config.WaypointSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Edits a copy: Escape/Back leaves the saved waypoint unchanged. */
public final class WaypointEditScreen extends WaypointFrame {
    private final WaypointSettings.Entry entry;
    private final boolean create;
    private final GuiTextField name = field(48), x = field(10), y = field(10), z = field(10), color = field(7);
    private final List<GuiTextField> fields = List.of(name, x, y, z, color);
    private String error = "";
    private static final int[] COLORS = {0xFFE74C66, 0xFFFFB85C, 0xFFF2DE68, 0xFF76D699, 0xFF64C2EF, 0xFFB099EF};
    @Override protected int preferredPanelWidth() { return 440; }
    @Override protected int preferredPanelHeight() { return 344; }

    public WaypointEditScreen(Screen parent, WaypointSettings.Entry original, boolean create) {
        super(parent, tr("Метка", "Waypoint")); this.entry = original.copy(); this.create = create;
        name.setValue(entry.name); x.setValue(Integer.toString(entry.x)); y.setValue(Integer.toString(entry.y)); z.setValue(Integer.toString(entry.z));
        color.setValue(ThemeColors.hex(entry.color)); name.setFocused(!StreamerMode.hideCoordinates());
    }
    @Override protected void init() {
        for (var field : fields)
            field.setFocused(field.isFocused() && (field == color || !StreamerMode.hideCoordinates()));
    }
    private static GuiTextField field(int maximum) {
        GuiTextField field = new GuiTextField(0, 0, 100, 24, ""); field.setMaxLength(maximum); field.setTextSize(11); return field;
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, create ? tr("Новая метка", "New waypoint") : tr("Изменить метку", "Edit waypoint"), mx, my);
        bodyTop = top + 47;
        maximumScroll = Math.max(0, 271 - (bodyBottom - bodyTop)); scroll = Math.clamp(scroll, 0, maximumScroll);
        int start = bodyTop - scroll;
        boolean privateLocation = StreamerMode.hideCoordinates();
        if (privateLocation) for (var field : fields) if (field != color) field.setFocused(false);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (!privateLocation) {
                input(g, name, tr("Название", "Name"), left + 20, start + 8, panelWidth - 40, mx, my, delta);
                int cell = Math.max(1, (panelWidth - 56) / 3);
                input(g, x, "X", left + 20, start + 61, cell, mx, my, delta);
                input(g, y, "Y", left + 28 + cell, start + 61, cell, mx, my, delta);
                input(g, z, "Z", left + 36 + 2 * cell, start + 61, cell, mx, my, delta);
                text(g, CustomFont.regular().ellipsize(WaypointScreen.dimension(entry.dimension), 11, panelWidth - 40), left + 20, start + 110, MUTED);
            } else {
                int textY = start + 25;
                for (String line : wrap(tr("Название и координаты скрыты режимом стримера. Метка сохранится с прежними значениями.",
                        "Name and coordinates are hidden by Streamer Mode. Their values are preserved when you save."), panelWidth - 40)) {
                    text(g, line, left + 20, textY, MUTED); textY += 15;
                }
            }
            input(g, color, tr("Цвет · HEX", "Colour · HEX"), left + 20, start + 139, 96, mx, my, delta);
            for (int i = 0; i < COLORS.length; i++) {
                int px = left + 128 + (i % 3) * 29, py = start + 148 + (i / 3) * 24;
                UiDraw.rounded(g, px, py, 22, 18, 5, COLORS[i]);
                if (py >= bodyTop && py + 18 <= bodyBottom) {
                    int selected = COLORS[i]; actions.add(new Action(px, py, 22, 18, () -> color.setValue(ThemeColors.hex(selected))));
                }
            }
            if (start + 201 >= bodyTop && start + 222 <= bodyBottom)
                button(g, left + 20, start + 201, 130, tr("Сохранить", "Save waypoint"), mx, my, this::save);
            if(!create && start+201>=bodyTop && start+222<=bodyBottom)
                button(g,left+panelWidth-108,start+201,88,tr("Удалить","Delete"),mx,my,()->{
                    if(WaypointsModule.removeSaved(entry.id,entry.scope))onClose();
                    else error=tr("Метка уже удалена или сменился сервер.","Waypoint removed or server changed.");
                });
            if (!error.isEmpty()) text(g, CustomFont.regular().ellipsize(error, 11, panelWidth - 40), left + 20, start + 234, 0xFFF28A8A);
        } finally { g.disableScissor(); }
        scrollbar(g, 271);
        footer(g, tr("Enter — сохранить · Escape — отменить", "Enter to save · Escape to cancel"));
    }

    private void input(GuiGraphicsExtractor g, GuiTextField field, String label, int px, int py, int w, int mx, int my, float delta) {
        text(g, label, px, py, MUTED);
        UiDraw.border(g, px, py + 16, w, 27, 5, ThemeColors.surface(0xFF15151C),
                field.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF888898));
        field.setX(px + 7); field.setY(py + 17); field.setWidth(w - 14); field.setHeight(25); field.render(g, mx, my, delta);
    }

    private void save() {
        try {
            entry.x = Integer.parseInt(x.getValue().strip()); entry.y = Integer.parseInt(y.getValue().strip()); entry.z = Integer.parseInt(z.getValue().strip());
            if (!WaypointSettings.validCoordinates(entry.x, entry.y, entry.z)) throw new NumberFormatException();
        } catch (NumberFormatException invalid) { error = tr("Проверь координаты: нужны целые числа в пределах мира.", "Use whole-number coordinates inside the world bounds."); return; }
        var parsed = ThemeColors.parseHex(color.getValue().strip());
        if (parsed.isEmpty()) { error = tr("Цвет нужен в формате #RRGGBB.", "Enter a colour as #RRGGBB."); return; }
        entry.color = parsed.getAsInt(); entry.name = WaypointSettings.cleanName(name.getValue());
        if (WaypointsModule.save(entry, create)) onClose();
        else error = tr("Не удалось сохранить: сменился сервер или достигнут лимит меток.", "Cannot save: the server changed or the waypoint limit was reached.");
    }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        for (var field : fields) field.setFocused(false);
        if (event.y() >= bodyTop && event.y() < bodyBottom) for (var field : fields) {
            if (StreamerMode.hideCoordinates() && field != color) continue;
            if (field.mouseClicked(event, doubled)) return true;
        }
        return super.panelMouseClicked(event, doubled);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) { save(); return true; }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            List<GuiTextField> available = StreamerMode.hideCoordinates() ? List.of(color) : fields;
            int current = -1; for (int i = 0; i < available.size(); i++) if (available.get(i).isFocused()) current = i;
            for (var field : fields) field.setFocused(false);
            available.get(Math.floorMod(current + (event.hasShiftDown() ? -1 : 1), available.size())).setFocused(true); return true;
        }
        for (var field : fields) if (field.keyPressed(event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) {
        for (var field : fields) if (field.charTyped(event)) return true;
        return super.charTyped(event);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        for (var field : fields) if (field.mouseDragged(event, dx, dy)) return true;
        return super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        for (var field : fields) if (field.mouseReleased(event)) return true;
        return super.panelMouseReleased(event);
    }
}
