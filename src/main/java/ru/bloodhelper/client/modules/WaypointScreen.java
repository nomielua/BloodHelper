package ru.bloodhelper.client.modules;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Current server/world only; other dimensions stay manageable, but never appear in the live HUD. */
public final class WaypointScreen extends WaypointFrame {
    private int entryCount;
    public WaypointScreen(Screen parent) { super(parent, tr("Метки", "Waypoints")); }
    @Override protected int preferredPanelWidth() { return 460; }
    @Override protected int preferredPanelHeight() { return listPanelHeight(77, entryCount, 65, 70); }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        var entries = WaypointsModule.currentEntries();
        entryCount = entries.size();
        frame(g, tr("Метки", "Waypoints"), mouseX, mouseY);
        boolean connected = !WaypointsModule.currentScope().isEmpty() && minecraft.player != null;
        if (connected) button(g, left + 14, top + 45, 130, tr("Добавить здесь", "Add here"), mouseX, mouseY,
                () -> WaypointsModule.createAtPlayer(this));
        text(g, entries.size() + " / 256", left + panelWidth - 73, top + 51, MUTED);
        bodyTop = top + 77;
        int totalHeight = entries.isEmpty() ? 70 : entries.size() * 65;
        maximumScroll = Math.max(0, totalHeight - Math.max(1, bodyBottom - bodyTop));
        scroll = Math.clamp(scroll, 0, maximumScroll);
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (entries.isEmpty()) {
                int y = bodyTop + 10;
                for (String line : wrap(connected
                        ? tr("Создай метку здесь или назначь клавишу в управлении Minecraft. У каждой метки свои название, цвет и координаты.",
                        "Add a waypoint here or assign its key in Minecraft Controls. Each place has its own name, colour and coordinates.")
                        : tr("Зайди в мир или на сервер, чтобы управлять его метками.", "Join a world or server to manage its waypoints."), panelWidth - 40)) {
                    text(g, line, left + 20, y, MUTED); y += 15;
                }
            }
            for (int index = 0; index < entries.size(); index++) {
                var entry = entries.get(index);
                int y = bodyTop + index * 65 - scroll;
                if (y + 62 < bodyTop || y >= bodyBottom) continue;
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, 59, 5, ThemeColors.surface(0xFF25252C));
                UiDraw.rounded(g, left + 23, y + 10, 6, 6, 3, entry.color);
                String title = StreamerMode.hideCoordinates() ? tr("Скрытая метка", "Hidden waypoint") : entry.name;
                text(g, CustomFont.regular().ellipsize(title, 11, panelWidth - 60), left + 36, y + 7, TEXT);
                if (!StreamerMode.hideCoordinates()) {
                    String location = entry.x + "  " + entry.y + "  " + entry.z + "  ·  " + dimension(entry.dimension);
                    CustomFont.regular().draw(g, CustomFont.regular().ellipsize(location, 9, panelWidth - 60), left + 23, y + 24, 9, MUTED);
                }
                int hitTop=Math.max(y,bodyTop),hitBottom=Math.min(y+33,bodyBottom);
                if(hitBottom>hitTop)actions.add(new Action(left+14,hitTop,panelWidth-28,hitBottom-hitTop,
                        ()->WaypointsModule.editSaved(entry.id,entry.scope,this)));
                // Only fully visible controls accept clicks, including at the scissor edges.
                if (y + 35 >= bodyTop && y + 56 <= bodyBottom) {
                    int x = left + panelWidth - 205;
                    button(g, x, y + 35, 57, entry.visible ? tr("Виден", "Visible") : tr("Скрыт", "Hidden"), mouseX, mouseY,
                            () -> { entry.visible = !entry.visible; WaypointsModule.changed(); });
                    button(g, x + 63, y + 35, 57, tr("Изменить", "Edit"), mouseX, mouseY,
                            () -> minecraft.gui.setScreen(new WaypointEditScreen(this, entry, false)));
                    button(g, x + 126, y + 35, 63, tr("Удалить", "Delete"), mouseX, mouseY,
                            () -> { WaypointsModule.removeSaved(entry.id,entry.scope); });
                }
            }
        } finally { g.disableScissor(); }
        scrollbar(g, totalHeight);
        footer(g, tr("Отдельно для каждого сервера и мира · HUD показывает текущее измерение",
                "Separate per server and world · HUD shows the current dimension"));
    }

    static String dimension(String id) {
        return switch (id) {
            case "minecraft:overworld" -> tr("Верхний мир", "Overworld");
            case "minecraft:the_nether" -> tr("Незер", "Nether");
            case "minecraft:the_end" -> tr("Энд", "The End");
            default -> id;
        };
    }
}

/** Same rounded, accent-aware surfaces and custom font as the main menu. */
abstract class WaypointFrame extends ModuleDetailScreen {
    private final long opened = System.nanoTime();
    WaypointFrame(Screen parent, String title) { super(parent, title); }
    @Override protected void frame(GuiGraphicsExtractor g, String title, int mx, int my) {
        layoutFrame();
        double progress = BloodHelperClient.config().animations ? Math.clamp((System.nanoTime() - opened) / (ru.bloodhelper.client.gui.RenderQuality.animationMillis(180) * 1_000_000.), 0, 1) : 1;
        double remaining = Math.pow(1 - progress, 3);
        top += (int)(remaining * 8);
        bodyTop = top + 48; bodyBottom = top + panelHeight - 26;
        actions.clear();
        ru.bloodhelper.client.gui.LiquidGlass.surfaceMenu(g, left, top, panelWidth, panelHeight, 10,
                ThemeColors.surface(0xF51C1C22), BloodHelperClient.config());
        CustomFont.medium().draw(g, CustomFont.medium().ellipsize(title, 14, Math.max(0, panelWidth - 112)), left + 14, top + 12, 14, TEXT);
        button(g, left + panelWidth - 76, top + 10, 62, tr("Назад", "Back"), mx, my, this::onClose);
    }
    @Override protected void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int mx, int my, Runnable callback) {
        Action action = new Action(x, y, w, 21, callback); actions.add(action);
        boolean hovered = action.contains(mx, my);
        UiDraw.border(g, x, y, w, 21, 5, ThemeColors.surface(hovered ? 0xFF55555D : 0xFF33333C),
                hovered ? ThemeColors.accent() : ThemeColors.surface(0xFF9999AA));
        String visible = CustomFont.medium().ellipsize(label, 10, Math.max(0, w - 10));
        CustomFont.medium().draw(g, visible, x + (w - CustomFont.medium().width(visible, 10)) / 2, y + 5, 10, TEXT);
    }
}
