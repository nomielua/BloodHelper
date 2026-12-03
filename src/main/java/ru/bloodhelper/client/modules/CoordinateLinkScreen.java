package ru.bloodhelper.client.modules;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.WaypointSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Every link opens an editable local confirmation; nothing is sent back to the server. */
public final class CoordinateLinkScreen extends WaypointFrame {
    private final WaypointSettings.Entry entry;
    private final Object connection;
    private final GuiTextField name = field(48), dimension = field(128), x = field(10), y = field(10), z = field(10);
    private final List<GuiTextField> fields = List.of(name, x, y, z, dimension);
    private String error = "";
    @Override protected int preferredPanelWidth() { return 440; }
    @Override protected int preferredPanelHeight() { return 363; }

    public CoordinateLinkScreen(Screen parent, WaypointSettings.Entry original, Object connection) {
        super(parent, tr("Метка из чата", "Chat waypoint"));
        this.entry = original.copy(); this.connection = connection;
        name.setValue(entry.name); dimension.setValue(entry.dimension);
        x.setValue(Integer.toString(entry.x)); y.setValue(Integer.toString(entry.y)); z.setValue(Integer.toString(entry.z));
        name.setFocused(true);
    }

    @Override protected void init() {
        for (var field : fields) field.setFocused(field.isFocused() && allowed());
    }

    private static GuiTextField field(int max) {
        GuiTextField field = new GuiTextField(0, 0, 100, 25, "");
        field.setMaxLength(max); field.setTextSize(11); return field;
    }
    private boolean allowed() {
        return connection == minecraft.getConnection() && minecraft.player != null && minecraft.level != null
                && BloodHelperClient.config().coordinateLinks.enabled && !StreamerMode.hideCoordinates() && !StreamerMode.hideChat();
    }
    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Создать метку", "Create waypoint"), mx, my);
        bodyTop = top + 47;
        if (!allowed()) {
            fields.forEach(field -> field.setFocused(false));
            text(g, tr("Ссылка недоступна", "Link unavailable"), left + 20, bodyTop + 15, MUTED);
            return;
        }
        int totalHeight = 290;
        maximumScroll = Math.max(0, totalHeight - (bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        int start = bodyTop - scroll;
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            input(g, name, tr("Название", "Name"), left + 20, start + 5, panelWidth - 40, mx, my, delta);
            int cell = Math.max(1, (panelWidth - 56) / 3);
            input(g, x, "X", left + 20, start + 55, cell, mx, my, delta);
            input(g, y, "Y", left + 28 + cell, start + 55, cell, mx, my, delta);
            input(g, z, "Z", left + 36 + 2 * cell, start + 55, cell, mx, my, delta);
            input(g, dimension, tr("Измерение", "Dimension"), left + 20, start + 105, panelWidth - 40, mx, my, delta);
            if (start + 155 >= bodyTop && start + 176 <= bodyBottom) {
                int cellWidth = Math.max(1, (panelWidth - 56) / 3);
                String[] ids = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"};
                for (int i = 0; i < ids.length; i++) {
                    String id = ids[i];
                    button(g, left + 20 + i * (cellWidth + 8), start + 155, cellWidth,
                            WaypointScreen.dimension(id), mx, my, () -> dimension.setValue(id));
                }
            }
            String note = BloodHelperClient.config().waypoints.enabled
                    ? tr("Проверь название и измерение перед сохранением.", "Check the name and dimension before saving.")
                    : tr("Метка сохранится. Чтобы видеть её в игре, включи Waypoints.", "The waypoint will be saved. Enable Waypoints to show it in game.");
            int noteY = start + 185;
            for (String line : wrap(note, panelWidth - 40)) { text(g, line, left + 20, noteY, MUTED); noteY += 15; }
            if (start + 230 >= bodyTop && start + 251 <= bodyBottom)
                button(g, left + 20, start + 230, 150, tr("Сохранить метку", "Save waypoint"), mx, my, this::save);
            if (!error.isEmpty()) text(g, CustomFont.regular().ellipsize(error, 11, panelWidth - 40), left + 20, start + 262, 0xFFF28A8A);
        } finally { g.disableScissor(); }
        scrollbar(g, totalHeight);
        footer(g, tr("Enter — сохранить · Escape — отменить", "Enter to save · Escape to cancel"));
    }

    private void input(GuiGraphicsExtractor g, GuiTextField field, String label, int px, int py, int w, int mx, int my, float delta) {
        text(g, label, px, py, MUTED);
        UiDraw.border(g, px, py + 15, w, 27, 5, ThemeColors.surface(0xFF15151C),
                field.isFocused() ? ThemeColors.accent() : ThemeColors.surface(0xFF888898));
        field.setX(px + 7); field.setY(py + 16); field.setWidth(w - 14); field.setHeight(25); field.render(g, mx, my, delta);
    }

    private void save() {
        if (!allowed()) return;
        try {
            entry.x = Integer.parseInt(x.getValue().strip()); entry.y = Integer.parseInt(y.getValue().strip()); entry.z = Integer.parseInt(z.getValue().strip());
            if (!WaypointSettings.validCoordinates(entry.x, entry.y, entry.z)) throw new NumberFormatException();
        } catch (NumberFormatException invalid) { error = tr("Проверь координаты.", "Check the coordinates."); return; }
        Identifier id = Identifier.tryParse(dimension.getValue().strip());
        if (id == null || !dimension.getValue().contains(":")) { error = tr("Пример измерения: minecraft:overworld", "Dimension example: minecraft:overworld"); return; }
        entry.dimension = id.toString(); entry.name = WaypointSettings.cleanName(name.getValue());
        if (WaypointsModule.save(entry, true)) onClose();
        else error = tr("Сервер сменился или достигнут лимит меток.", "The server changed or the waypoint limit was reached.");
    }
    @Override public void onClose() { minecraft.gui.setScreen(connection == minecraft.getConnection() ? parent : null); }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        fields.forEach(field -> field.setFocused(false));
        if (allowed() && event.y() >= bodyTop && event.y() < bodyBottom)
            for (var field : fields) if (field.mouseClicked(event, doubled)) return true;
        return super.panelMouseClicked(event, doubled);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (!allowed()) return super.keyPressed(event);
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) { save(); return true; }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
            int index = -1; for (int i = 0; i < fields.size(); i++) if (fields.get(i).isFocused()) index = i;
            fields.forEach(field -> field.setFocused(false));
            fields.get(Math.floorMod(index + (event.hasShiftDown() ? -1 : 1), fields.size())).setFocused(true); return true;
        }
        for (var field : fields) if (field.keyPressed(event)) return true;
        return super.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event) {
        if (allowed()) for (var field : fields) if (field.charTyped(event)) return true;
        return super.charTyped(event);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (allowed()) for (var field : fields) if (field.mouseDragged(event, dx, dy)) return true;
        return super.panelMouseDragged(event, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent event) {
        for (var field : fields) if (field.mouseReleased(event)) return true;
        return super.panelMouseReleased(event);
    }
}
