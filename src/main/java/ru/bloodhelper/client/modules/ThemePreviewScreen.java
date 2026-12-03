package ru.bloodhelper.client.modules;

import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.config.ThemePreset;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.gui.LiquidGlass;
import ru.bloodhelper.client.gui.ThemeColors;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.hud.MusicWidget;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Theme gallery with detached previews; only the Apply button commits a palette. */
public final class ThemePreviewScreen extends ModuleDetailScreen {
    private final EnumMap<ThemePreset, ClientConfig> previews = new EnumMap<>(ThemePreset.class);
    private ThemePreset selected = ThemePreset.BLOOD;

    public ThemePreviewScreen(Screen parent) {
        super(parent, tr("Темы с предпросмотром", "Theme preview"));
        for (ThemePreset preset : ThemePreset.values()) previews.put(preset, preset.preview(BloodHelperClient.config()));
    }

    @Override protected int preferredPanelWidth() { return 740; }
    @Override protected int preferredPanelHeight() { return 440; }

    private void apply() {
        // Rebase the sparse palette onto the current config, not the earlier preview snapshot.
        ConfigStore.applyAppearance(selected.appearance());
        MusicWidget.resetMotion();
        ChatTools.refreshTimestampColors();
        onClose();
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Темы с предпросмотром", "Theme preview"), mx, my);
        int column = Math.min(190, panelWidth / 3);
        int listX = left + 14, right = left + column + 26;
        int previewWidth = Math.max(1, panelWidth - column - 40);
        int rowHeight = Math.clamp((bodyBottom - bodyTop - 22) / 4 - 4, 18, 69);
        text(g, tr("Готовые темы", "Built-in themes"), listX, bodyTop, MUTED);
        for (int i = 0; i < ThemePreset.values().length; i++) {
            ThemePreset theme = ThemePreset.values()[i];
            card(g, theme, listX, bodyTop + 22 + i * (rowHeight + 4), column, rowHeight, mx, my);
        }
        ClientConfig candidate = previews.get(selected);
        raw(g, selected.title(), right, bodyTop, 14, ThemeColors.text(TEXT));
        raw(g, fit(tr(selected.descriptionRu(), selected.descriptionEn()), 9, previewWidth),
                right, bodyTop + 19, 9, ThemeColors.text(MUTED));
        int previewY = bodyTop + 38;
        int previewHeight = Math.max(1, bodyBottom - previewY - 36);
        drawPreview(g, candidate, right, previewY, previewWidth, previewHeight);
        int applyWidth = Math.min(156, Math.max(1, (previewWidth - 8) / 2));
        int cancelWidth = Math.min(110, Math.max(1, (previewWidth - 8) / 2));
        int applyX = right + previewWidth - applyWidth;
        button(g, applyX - cancelWidth - 8, bodyBottom - 22, cancelWidth,
                tr("Отмена", "Cancel"), mx, my, this::onClose);
        button(g, applyX, bodyBottom - 22, applyWidth,
                tr("Применить ", "Apply ") + selected.title(), mx, my, this::apply);
        footer(g, tr("Меняются только цвета и поверхности. Модули и расположение HUD сохраняются.",
                "Only colors and surfaces change. Modules and HUD placement stay as configured."));
    }

    private void card(GuiGraphicsExtractor g, ThemePreset theme, int x, int y, int w, int h, int mx, int my) {
        ClientConfig candidate = previews.get(theme);
        Action action = new Action(x, y, w, h, () -> selected = theme);
        actions.add(action);
        boolean chosen = selected == theme, hovered = action.contains(mx, my);
        UiDraw.rounded(g, x, y, w, h, 8, ThemeColors.surface(chosen ? 0xFF34343E : hovered ? 0xFF2B2B35 : 0xFF222229));
        UiDraw.outline(g, x, y, w, h, 8, chosen ? candidate.accent : ThemeColors.line());
        int swatch = Math.min(34, h - 12);
        int sx = x + 8, sy = y + (h - swatch) / 2;
        UiDraw.rounded(g, sx, sy, swatch, swatch, 6, surface(candidate, candidate.backgroundColor));
        if (swatch >= 14) UiDraw.rounded(g, sx + 5, sy + 6, Math.max(1, swatch - 10), 3, 1, candidate.accent);
        if (swatch >= 24) {
            UiDraw.rounded(g, sx + 5, sy + 14, Math.max(1, swatch - 16), 2, 1, foreground(candidate, true));
            UiDraw.rounded(g, sx + 5, sy + 20, Math.max(1, swatch - 12), 2, 1, foreground(candidate, true));
        }
        int tx = sx + swatch + 9, textWidth = w - (tx - x) - 8;
        raw(g, fit(theme.title(), 12, textWidth), tx, y + h / 2f - (h >= 32 ? 12 : 6), 12, ThemeColors.text(TEXT));
        String material = switch (candidate.surfaceStyle) {
            case "MATTE" -> tr("Матовая", "Matte");
            case "OUTLINE" -> tr("Контурная", "Outline");
            default -> "LIGHT".equals(candidate.themeMode) ? tr("Светлое стекло", "Light glass") : tr("Тёмное стекло", "Dark glass");
        };
        if (h >= 32) raw(g, fit(material, 8, textWidth), tx, y + h / 2f + 5, 8, ThemeColors.text(MUTED));
    }

    private void drawPreview(GuiGraphicsExtractor g, ClientConfig c, int x, int y, int w, int h) {
        // A stable sample makes palette differences visible even without a world loaded.
        UiDraw.rounded(g, x, y, w, h, 9, 0xFF344958);
        g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        try {
            int horizon = y + h * 2 / 3;
            g.fill(x, horizon, x + w, y + h, 0xFF3C5147);
            for (int i = 0; i < 7; i++) {
                int bw = Math.max(1, w / 7), bx = x + i * bw;
                int height = 12 + (i * 19 % 45);
                g.fill(bx, horizon - height, bx + bw + 1, horizon, i % 2 == 0 ? 0xFF324841 : 0xFF2D403C);
            }
            int fg = foreground(c, false), muted = foreground(c, true);
            int pad = Math.min(14, Math.max(4, w / 20));
            int bannerWidth = Math.min(w - 2 * pad, 180);
            panel(g, c, x + pad, y + 12, bannerWidth, 27, false);
            UiDraw.rounded(g, x + pad + 8, y + 21, 3, 10, 1, c.accent);
            raw(g, fit("BloodHelper  ·  144 FPS", 9, bannerWidth - 24), x + pad + 17, y + 21, 9, fg);
            if (h < 144 || w < 180) {
                raw(g, fit(tr("Образец оформления", "Appearance sample"), 9, w - pad * 2), x + pad, y + h - 20, 9, 0xFFF0F3F7);
                return;
            }
            int menuW = Math.min(w - pad * 2, 288);
            int menuH = Math.min(112, h - 100);
            int menuX = x + (w - menuW) / 2, menuY = y + 51;
            panel(g, c, menuX, menuY, menuW, menuH, true);
            raw(g, tr("Оформление", "Appearance"), menuX + 12, menuY + 10, 11, fg);
            int pillWidth = Math.min(64, menuW / 3);
            UiDraw.rounded(g, menuX + menuW - pillWidth - 10, menuY + 9, pillWidth, 15, 4, UiDraw.alpha(c.accent, 42));
            raw(g, fit(selected.title(), 8, pillWidth - 10), menuX + menuW - pillWidth - 5, menuY + 13, 8,
                    ThemeColors.text(c.accent, c.accent, "LIGHT".equals(c.themeMode)));
            if (menuH >= 78) {
                int sidebar = Math.max(48, menuW / 3);
                raw(g, "HUD", menuX + 12, menuY + 38, 9, muted);
                raw(g, tr("Цвета", "Colors"), menuX + 12, menuY + 57, 9, fg);
                UiDraw.rounded(g, menuX + 7, menuY + 55, 2, 12, 1, c.accent);
                int controlsX = menuX + sidebar, controlsW = menuW - sidebar - 14;
                raw(g, tr("Акцент", "Accent"), controlsX, menuY + 38, 9, fg);
                for (int i = 0; i < 4; i++)
                    UiDraw.rounded(g, controlsX + i * 18, menuY + 55, 12, 12, 4,
                            i == 0 ? c.accent : surface(c, i == 1 ? 0xFF23242B : i == 2 ? 0xFF70747F : 0xFFB5BAC3));
                if (menuH >= 105) {
                    raw(g, tr("Прозрачность", "Opacity"), controlsX, menuY + 78, 8, muted);
                    UiDraw.rounded(g, controlsX, menuY + 94, controlsW, 2, 1, UiDraw.alpha(muted, 80));
                    int activeW = Math.max(1, controlsW * c.backgroundAlpha / 255);
                    UiDraw.rounded(g, controlsX, menuY + 94, activeW, 2, 1, c.accent);
                    UiDraw.rounded(g, controlsX + activeW - 3, menuY + 92, 6, 6, 3, c.accent);
                }
            }
            int hudY = y + h - 49, hudW = Math.min(182, (w - 3 * pad) * 3 / 5), secondW = w - 3 * pad - hudW;
            panel(g, c, x + pad, hudY, hudW, 37, false);
            UiDraw.rounded(g, x + pad + 7, hudY + 8, 21, 21, 5, UiDraw.alpha(c.accent, 190));
            raw(g, fit(tr("Музыка рядом", "Music with you"), 9, hudW - 42), x + pad + 36, hudY + 8, 9, fg);
            UiDraw.rounded(g, x + pad + 36, hudY + 25, Math.max(1, hudW - 46), 2, 1, UiDraw.alpha(muted, 80));
            UiDraw.rounded(g, x + pad + 36, hudY + 25, Math.max(1, (hudW - 46) / 2), 2, 1, c.accent);
            int cooldownX = x + pad * 2 + hudW;
            panel(g, c, cooldownX, hudY, secondW, 37, false);
            raw(g, fit(tr("Жемчуг", "Pearl"), 9, secondW - 16), cooldownX + 8, hudY + 8, 9, fg);
            raw(g, "3.2 s", cooldownX + 8, hudY + 22, 8, muted);
        } finally { g.disableScissor(); }
        UiDraw.outline(g, x, y, w, h, 9, ThemeColors.line());
    }

    private static void panel(GuiGraphicsExtractor g, ClientConfig candidate, int x, int y, int w, int h, boolean menu) {
        int tint = surface(candidate, menu ? 0xFA19191D : candidate.backgroundColor);
        if (menu) LiquidGlass.surfaceMenu(g, x, y, w, h, 8, tint, candidate);
        else LiquidGlass.surface(g, x, y, w, h, 8, UiDraw.alpha(tint, candidate.backgroundAlpha), candidate);
    }
    private static int surface(ClientConfig c, int original) {
        return ThemeColors.surface(original, c.accent, "LIGHT".equals(c.themeMode));
    }
    private static int foreground(ClientConfig c, boolean muted) {
        return ThemeColors.text(muted ? MUTED : TEXT, c.accent, "LIGHT".equals(c.themeMode));
    }
    private static String fit(String value, float size, int width) {
        return CustomFont.regular().ellipsize(value, size, Math.max(0, width));
    }
    private static void raw(GuiGraphicsExtractor g, String text, float x, float y, float size, int color) {
        CustomFont.regular().drawRaw(g, text, x, y, size, color);
    }
}
