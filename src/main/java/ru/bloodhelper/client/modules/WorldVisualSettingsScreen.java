package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.WorldVisualSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.GuiTextField;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Shared detail window for four separately enabled visual modules. */
public final class WorldVisualSettingsScreen extends ModuleDetailScreen {
    public enum Section { TIME, WEATHER, FULLBRIGHT, AMBIENCE }
    private final Section section;
    private final GuiTextField input = new GuiTextField(0, 0, 100, 21, "");
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private boolean updatingInput;
    private int viewportTop, viewportBottom;
    private List<BiomeRow> biomes;
    private Object biomeRegistryLevel;
    private record BiomeRow(String id, String name) {}
    private record Slider(int x, int y, int width, int min, int max, IntConsumer change) {}

    public WorldVisualSettingsScreen(Screen parent, Section section) {
        super(parent, switch (section) {
            case TIME -> "Time Changer"; case WEATHER -> "Weather Changer";
            case FULLBRIGHT -> "FullBright"; case AMBIENCE -> "Ambience";
        });
        this.section = section;
        input.setMaxLength(section == Section.TIME ? 5 : 160);
        input.setTextSize(11);
        if (section == Section.TIME) input.setValue(Integer.toString(ru.bloodhelper.client.config.ConfigStore.get().worldVisuals.customTime));
        input.setResponder(value -> {
            if (updatingInput) return;
            scroll = 0;
            if (section == Section.TIME && value.matches("\\d{1,5}")) {
                int time = Integer.parseInt(value);
                if (time <= 23999) {
                    var s = ru.bloodhelper.client.config.ConfigStore.get().worldVisuals; s.customTime = time; s.timePreset = "CUSTOM";
                    save();
                }
            }
        });
    }

    @Override protected int preferredPanelHeight() { return section == Section.AMBIENCE ? 410 : 300; }
    @Override protected int preferredPanelWidth() { return 560; }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var s = ru.bloodhelper.client.config.ConfigStore.get().worldVisuals;
        frame(g, switch (section) {
            case TIME -> tr("Время суток · Time Changer", "Time Changer");
            case WEATHER -> tr("Погода · Weather Changer", "Weather Changer");
            case FULLBRIGHT -> "FullBright"; case AMBIENCE -> tr("Окружение биома · Ambience", "Biome atmosphere · Ambience");
        }, mx, my);
        sliders.clear();
        button(g, left + 14, bodyTop, 120, enabled(s) ? tr("Включено", "Enabled") : tr("Выключено", "Disabled"), mx, my,
                () -> { setEnabled(s, !enabled(s)); save(); });
        text(g, CustomFont.regular().ellipsize(tr("Изменения видны только вам", "Changes are visible only to you"),
                11, Math.max(0, panelWidth - 160)), left + 146, bodyTop + 6, MUTED);
        bodyTop += 32;
        viewportTop = bodyTop; viewportBottom = bodyBottom;
        int contentActionsStart = actions.size();
        if (section != Section.AMBIENCE) {
            scrollbar(g, section == Section.TIME ? 145 : 160);
            g.enableScissor(left + 10, viewportTop, left + panelWidth - 10, viewportBottom);
            bodyTop -= scroll;
        }
        try {
            switch (section) {
                case TIME -> time(g, mx, my, delta, s);
                case WEATHER -> weather(g, mx, my, s);
                case FULLBRIGHT -> {
                    slider(g, bodyTop + 30, tr("Яркость", "Brightness"), s.brightnessPercent, 0, 100, "%", v -> s.brightnessPercent = v);
                    paragraph(g, tr("Подсветка тёмных участков мира. После выключения вернётся обычное освещение.",
                            "Brightens dark areas of the world. Disable to restore normal lighting."), bodyTop + 90);
                }
                case AMBIENCE -> ambience(g, mx, my, delta, s);
            }
        } finally {
            if (section != Section.AMBIENCE) {
                bodyTop = viewportTop;
                g.disableScissor();
                for (int i = actions.size() - 1; i >= contentActionsStart; i--)
                    if (actions.get(i).y() < viewportTop || actions.get(i).y() + actions.get(i).height() > viewportBottom)
                        actions.remove(i);
            }
        }
        footer(g, enabled(s) ? tr("Предпросмотр в мире · настройки сохраняются автоматически", "World preview · settings save automatically")
                : tr("Модуль выключен · параметры можно настроить заранее", "Module disabled · you can adjust preferences in advance"));
    }

    private void time(GuiGraphicsExtractor g, int mx, int my, float delta, WorldVisualSettings s) {
        int width = Math.max(30, (panelWidth - 46) / 4);
        for (int i = 0; i < WorldVisualSettings.TIMES.size(); i++) {
            String mode = WorldVisualSettings.TIMES.get(i);
            String label = switch (mode) { case "DAY" -> tr("День", "Day"); case "EVENING" -> tr("Вечер", "Evening");
                case "NIGHT" -> tr("Ночь", "Night"); default -> tr("Своё", "Custom"); };
            int x = left + 14 + i * (width + 6);
            button(g, x, bodyTop, width, label, mx, my, () -> { s.timePreset = mode; save(); });
            if (mode.equals(s.timePreset)) UiDraw.outline(g, x, bodyTop, width, 21, 6, ThemeColors.accent());
        }
        slider(g, bodyTop + 47, tr("Своё время", "Custom time"), s.customTime, 0, 23999, "", v -> {
            s.customTime = v; s.timePreset = "CUSTOM";
            updatingInput = true;
            try { input.setValue(Integer.toString(v)); } finally { updatingInput = false; }
        });
        text(g, tr("Точное значение (0–23999)", "Exact value (0–23999)"), left + 14, bodyTop + 92, MUTED);
        field(g, bodyTop + 110, Math.min(150, panelWidth - 28), mx, my, delta, "0–23999");
        if (!input.getValue().matches("\\d{1,5}") || Integer.parseInt(input.getValue()) > 23999)
            text(g, tr("Введите число от 0 до 23999", "Enter a number from 0 to 23999"), left + 176, bodyTop + 116, 0xFFF39B9B);
    }

    private void weather(GuiGraphicsExtractor g, int mx, int my, WorldVisualSettings s) {
        int width = Math.max(30, (panelWidth - 40) / 3);
        for (int i = 0; i < WorldVisualSettings.WEATHER.size(); i++) {
            String mode = WorldVisualSettings.WEATHER.get(i);
            String label = switch (mode) { case "RAIN" -> tr("Дождь", "Rain"); case "SNOW" -> tr("Снег", "Snow"); default -> tr("Ясно", "Clear"); };
            int x = left + 14 + i * (width + 6);
            button(g, x, bodyTop, width, label, mx, my, () -> { s.weather = mode; save(); });
            if (mode.equals(s.weather)) UiDraw.outline(g, x, bodyTop, width, 21, 6, ThemeColors.accent());
        }
        slider(g, bodyTop + 47, tr("Интенсивность осадков", "Precipitation intensity"), s.precipitationPercent, 10, 100, "%", v -> s.precipitationPercent = v);
        paragraph(g, tr("Дождь и снег видны на открытом воздухе. В измерениях без погоды осадки не добавляются.",
                "Rain and snow appear outdoors. Dimensions without weather stay unchanged."), bodyTop + 106);
    }

    private void ambience(GuiGraphicsExtractor g, int mx, int my, float delta, WorldVisualSettings s) {
        field(g, bodyTop, panelWidth - 28, mx, my, delta, tr("Поиск биома по названию или ID", "Search biome name or ID"));
        bodyTop += 31;
        if (minecraft.level == null) {
            paragraph(g, tr("Откройте мир, чтобы выбрать биом из его списка. Сохранённый биом: ",
                    "Join a world to choose one of its biomes. Saved biome: ") + s.biome, bodyTop + 12);
            return;
        }
        if (biomes == null || biomeRegistryLevel != minecraft.level) {
            biomeRegistryLevel = minecraft.level;
            biomes = minecraft.level.registryAccess().lookupOrThrow(Registries.BIOME).keySet().stream().map(id -> {
                String key = "biome." + id.getNamespace() + "." + id.getPath().replace('/', '.');
                String name = Component.translatable(key).getString();
                return new BiomeRow(id.toString(), name.equals(key) ? id.toString() : name);
            }).sorted(Comparator.comparing((BiomeRow row) -> !row.id.equals("minecraft:pale_garden"))
                    .thenComparing(BiomeRow::name)).toList();
        }
        String query = input.getValue().strip().toLowerCase(Locale.ROOT);
        var rows = biomes.stream().filter(row -> row.id.contains(query) || row.name.toLowerCase(Locale.ROOT).contains(query)).toList();
        scrollbar(g, Math.max(45, rows.size() * 43));
        g.enableScissor(left + 10, bodyTop, left + panelWidth - 10, bodyBottom);
        try {
            if (rows.isEmpty()) text(g, tr("Биомы не найдены", "No biomes found"), left + 18, bodyTop + 8, MUTED);
            for (int i = Math.max(0, scroll / 43); i < rows.size(); i++) {
                int y = bodyTop + i * 43 - scroll;
                if (y >= bodyBottom) break;
                var row = rows.get(i);
                boolean selected = row.id.equals(s.biome);
                UiDraw.rounded(g, left + 14, y, panelWidth - 28, 38, 6, ThemeColors.surface(selected ? 0xFF3B303A : 0xFF27272E));
                text(g, CustomFont.regular().ellipsize(row.name, 11, panelWidth - 138), left + 23, y + 6, TEXT);
                CustomFont.regular().draw(g, CustomFont.regular().ellipsize(row.id, 9, panelWidth - 138), left + 23, y + 22, 9, MUTED);
                if (y >= bodyTop && y + 31 <= bodyBottom) button(g, left + panelWidth - 101, y + 8, 78,
                        selected ? tr("Выбран", "Selected") : tr("Выбрать", "Select"), mx, my, () -> { s.biome = row.id; save(); });
            }
        } finally { g.disableScissor(); }
    }

    private void field(GuiGraphicsExtractor g, int y, int width, int mx, int my, float delta, String hint) {
        UiDraw.rounded(g, left + 14, y, width, 23, 6, ThemeColors.surface(0xFF27272E));
        input.setX(left + 21); input.setY(y + 1); input.setWidth(width - 14); input.setHeight(21);
        input.setHint(hint); input.render(g, mx, my, delta);
    }
    private void paragraph(GuiGraphicsExtractor g, String message, int y) {
        for (String line : wrap(message, panelWidth - 40)) { if (y + 14 > bodyBottom) break; text(g, line, left + 18, y, MUTED); y += 15; }
    }
    private void slider(GuiGraphicsExtractor g, int y, String label, int value, int min, int max, String suffix, IntConsumer change) {
        int x = left + 18, width = Math.max(16, panelWidth - 40);
        text(g, label + ": " + value + suffix, x, y, TEXT);
        float fraction = Math.clamp((value - min) / (float)(max - min), 0, 1);
        UiDraw.rounded(g, x, y + 24, width, 3, 1, ThemeColors.surface(0xFF55555F));
        UiDraw.rounded(g, x, y + 24, Math.round(width * fraction), 3, 1, ThemeColors.accent());
        UiDraw.rounded(g, x + Math.round(width * fraction) - 4, y + 20, 8, 11, 4, TEXT);
        sliders.add(new Slider(x, y + 16, width, min, max, change));
    }
    private boolean enabled(WorldVisualSettings s) { return switch (section) {
        case TIME -> s.timeEnabled; case WEATHER -> s.weatherEnabled;
        case FULLBRIGHT -> s.fullBrightEnabled; case AMBIENCE -> s.ambienceEnabled;
    }; }
    private void setEnabled(WorldVisualSettings s, boolean value) { switch (section) {
        case TIME -> s.timeEnabled = value; case WEATHER -> s.weatherEnabled = value;
        case FULLBRIGHT -> s.fullBrightEnabled = value; case AMBIENCE -> s.ambienceEnabled = value;
    } }
    private void save() { BloodHelperClient.saveConfig(); }
    private void changeSlider(double x) {
        if (dragging == null) return;
        dragging.change.accept((int)Math.round(dragging.min + (dragging.max - dragging.min)
                * Math.clamp((x - dragging.x) / dragging.width, 0, 1)));
    }
    private void finishDrag() { if (dragging != null) { dragging = null; save(); } }
    @Override protected boolean panelMouseClicked(MouseButtonEvent e, boolean doubled) {
        boolean inside = e.y() >= viewportTop && e.y() < viewportBottom;
        if ((section == Section.TIME || section == Section.AMBIENCE) && inside && input.mouseClicked(e, doubled)) return true;
        if (!inside) input.setFocused(false);
        if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && inside) for (var slider : sliders)
            if (e.x() >= slider.x - 5 && e.x() <= slider.x + slider.width + 5 && e.y() >= slider.y && e.y() < slider.y + 21) {
                dragging = slider; changeSlider(e.x()); return true;
            }
        return super.panelMouseClicked(e, doubled);
    }
    @Override protected boolean panelMouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (dragging != null) { changeSlider(e.x()); return true; }
        return input.mouseDragged(e, dx, dy) || super.panelMouseDragged(e, dx, dy);
    }
    @Override protected boolean panelMouseReleased(MouseButtonEvent e) {
        if (dragging != null) { finishDrag(); return true; }
        return input.mouseReleased(e) || super.panelMouseReleased(e);
    }
    @Override public boolean keyPressed(KeyEvent e) { return input.keyPressed(e) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return input.charTyped(e) || super.charTyped(e); }
    @Override public void removed() { finishDrag(); }
}
