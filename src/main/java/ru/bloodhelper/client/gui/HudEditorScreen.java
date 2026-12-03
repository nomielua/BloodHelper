package ru.bloodhelper.client.gui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.hud.HudRenderer;
import ru.bloodhelper.client.hud.HudWidgets;
import ru.bloodhelper.client.hud.HudStyle;
import ru.bloodhelper.client.modules.CombatHudModule;

import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class HudEditorScreen extends Screen {
    private final Screen parent;
    private final boolean combatLayout;
    private final HudInteraction interaction = new HudInteraction();
    private HudRenderer.Bounds toolbar;
    private HudRenderer.Bounds done;
    private HudRenderer.Bounds adaptiveButton, guidesButton, recoverButton;
    private java.util.Map<String,HudRenderer.Bounds> toolbarLayout = java.util.Map.of();
    private HudRenderer.Bounds cachedToolbar;
    private int toolbarScreenWidth, toolbarScreenHeight;

    public HudEditorScreen(Screen parent) { this(parent, false); }
    public HudEditorScreen(Screen parent, boolean combatLayout) {
        super(Component.literal("BLOODHELPER • " + (combatLayout ? "Combat HUD" : tr("Редактор HUD", "HUD Editor"))));
        this.parent = parent;
        this.combatLayout = combatLayout;
    }
    public boolean combatLayout() { return combatLayout; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) super.extractBackground(g, mouseX, mouseY, delta);
        else minecraft.gui.hud.extractDeferredSubtitles();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x600C090A);
        for (int x = width / 2 % 40; x < width; x += 40) g.fill(x, 0, x + 1, height, 0x07FFFFFF);
        for (int y = height / 2 % 40; y < height; y += 40) g.fill(0, y, width, y + 1, 0x07FFFFFF);
        HudRenderer.renderCombatPreview(g); // Enabled modules, with placeholders for empty widgets in either layout.
        interaction.render(g, mouseX, mouseY, false);
        if(HudRenderer.bounds().isEmpty()) {
            String empty=tr("Включите HUD-модули в меню.", "Enable HUD modules in the menu.");
            var font=CustomFont.regular();
            font.draw(g,font.ellipsize(empty,10,width-30),(width-Math.min(width-30,font.width(empty,10)))/2, height/2-5,10,HudStyle.MUTED);
        }
        if (!interaction.active()) drawToolbar(g, mouseX, mouseY);
        else { toolbar = null; done = null; adaptiveButton = guidesButton = recoverButton = null; }
    }

    private void drawToolbar(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int panelWidth = Math.min(344, Math.max(1, width - 20));
        int panelHeight = Math.min(68, Math.max(1, height - 12));
        toolbar = freeToolbar(panelWidth, panelHeight);
        int x = toolbar.x(), y = toolbar.y();
        UiDraw.border(g, x, y, panelWidth, panelHeight, 6, ThemeColors.surface(0xF519191C), ThemeColors.surface(0xFF35353B));
        int accent = BloodHelperClient.config().accent;
        if (panelWidth > 2 && panelHeight > 12)
            g.fill(x + 1, y + 6, x + 2, y + panelHeight - 6, UiDraw.alpha(accent, 190));
        g.enableScissor(x, y, x + panelWidth, y + panelHeight);
        var regular = CustomFont.regular();
        var medium = CustomFont.medium();
        int inset = Math.min(6, Math.max(0, (panelWidth - 1) / 2));
        int buttonWidth = Math.min(44, Math.max(1, panelWidth - inset * 2));
        int buttonHeight = Math.min(16, Math.max(1, panelHeight - 8));
        done = new HudRenderer.Bounds(x + panelWidth - buttonWidth - inset, y + Math.min(4, panelHeight - buttonHeight), buttonWidth, buttonHeight);
        boolean overDone = done.contains(mouseX, mouseY);
        UiDraw.border(g, done.x(), done.y(), done.width(), done.height(), 2,
                ThemeColors.surface(overDone ? 0xFF2D2528 : 0xFF252528), overDone ? UiDraw.alpha(accent, 160) : ThemeColors.surface(0xFF3C3C42));
        String finish = tr("Готово", "Done");
        finish = medium.ellipsize(finish, 8, Math.max(0, buttonWidth - 6));
        medium.draw(g, finish, done.x() + (done.width() - medium.width(finish, 8)) / 2,
                done.y() + 3, 8, HudStyle.TEXT);

        float titleWidth = Math.max(0, done.x() - x - 17);
        String title = interaction.selectedCount() > 1 ? tr("Выбрано: ", "Selected: ") + interaction.selectedCount() : interaction.selected() == null ? (combatLayout ? tr("Боевой HUD", "Combat HUD") : tr("Обычный HUD", "Normal HUD")) : selectionLabel(titleWidth);
        medium.draw(g, medium.ellipsize(title, 8.5f, titleWidth), x + 9, y + 6, 8.5f, HudStyle.TEXT);
        adaptiveButton = guidesButton = recoverButton = null;
        if (panelWidth >= 250 && panelHeight >= 62) {
            int width = (panelWidth - 26) / 3;
            adaptiveButton = toolbarButton(g, x+8, y+27, width,
                    tr("Адаптация: ", "Adaptive: ") + (BloodHelperClient.config().hudEditor.adaptive ? tr("да", "on") : tr("нет", "off")), mouseX, mouseY);
            guidesButton = toolbarButton(g, x+13+width, y+27, width,
                    tr("Направляющие: ", "Guides: ") + (BloodHelperClient.config().hudEditor.guides ? tr("да", "on") : tr("нет", "off")), mouseX, mouseY);
            recoverButton = toolbarButton(g, x+18+width*2, y+27, width, tr("Вернуть на экран", "Return to screen"), mouseX, mouseY);
        }
        String hint = tr("Shift: выбор · Края: размер · Ctrl+Z: отмена · Alt: без магнита",
                "Shift: select · Edges: resize · Ctrl+Z: undo · Alt: free move");
        regular.draw(g, regular.ellipsize(hint, 7.5f, Math.max(0, panelWidth - 18)),
                x + 9, y + Math.max(28,panelHeight - 15), 7.5f, HudStyle.MUTED);
        g.disableScissor();
    }

    private HudRenderer.Bounds toolbarButton(GuiGraphicsExtractor g,int x,int y,int width,String text,int mx,int my) {
        var box = new HudRenderer.Bounds(x,y,width,17);
        boolean hover = box.contains(mx,my);
        UiDraw.border(g,x,y,width,17,3,ThemeColors.surface(hover?0xFF353039:0xFF28282E),ThemeColors.surface(0xFF45454C));
        var font = CustomFont.regular();
        String label = font.ellipsize(text,7.5f,width-8);
        font.draw(g,label,x+(width-font.width(label,7.5f))/2,y+4,7.5f,HudStyle.TEXT);
        return box;
    }

    private String selectionLabel(float availableWidth) {
        String selected = interaction.selected();
        String name = HudWidgets.get(selected, BloodHelperClient.config()).title();
        if (selected.startsWith("itemCounter.")) {
            var id = net.minecraft.resources.Identifier.tryParse(selected.substring("itemCounter.".length()));
            if (id != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id))
                name = UiLanguage.text(new net.minecraft.world.item.ItemStack(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id)).getHoverName());
        }
        String scale = " · " + String.format(Locale.ROOT, "%.0f%%", position(selected).scale / ClientConfig.DEFAULT_HUD_SCALE * 100);
        var font = CustomFont.medium();
        return font.ellipsize(name, 8.5f, Math.max(0, availableWidth - font.width(scale, 8.5f))) + scale;
    }

    private HudRenderer.Bounds freeToolbar(int w, int h) {
        if(cachedToolbar!=null && cachedToolbar.width()==w && cachedToolbar.height()==h
                && toolbarScreenWidth==width && toolbarScreenHeight==height && toolbarLayout.equals(HudRenderer.bounds()))return cachedToolbar;
        toolbarLayout=java.util.Map.copyOf(HudRenderer.bounds());toolbarScreenWidth=width;toolbarScreenHeight=height;
        cachedToolbar=findFreeToolbar(w,h);return cachedToolbar;
    }

    private HudRenderer.Bounds findFreeToolbar(int w, int h) {
        int left = Math.min(10, Math.max(0, width - w));
        int right = Math.max(0, width - w - 10);
        int top = Math.min(10, Math.max(0, height - h));
        int bottom = Math.max(0, height - h - 10);
        int center = Math.max(0, (width - w) / 2);
        var columns = new LinkedHashSet<Integer>();
        columns.add(center); columns.add(left); columns.add(right);
        var rows = new LinkedHashSet<Integer>();
        rows.add(bottom); rows.add(top);
        // Also check gaps beside user-positioned blocks instead of jumping straight to the center.
        for (var box : HudRenderer.bounds().values()) {
            if(columns.size()>=32 || rows.size()>=32)break;
            columns.add(Math.clamp(box.x() - w - 8, 0, Math.max(0, width - w)));
            columns.add(Math.clamp(box.x() + box.width() + 8, 0, Math.max(0, width - w)));
            rows.add(Math.clamp(box.y() - h - 8, 0, Math.max(0, height - h)));
            rows.add(Math.clamp(box.y() + box.height() + 8, 0, Math.max(0, height - h)));
        }
        rows.add(Math.max(0, (height - h) / 2));
        HudRenderer.Bounds best = new HudRenderer.Bounds(center, bottom, w, h);
        long score = Long.MAX_VALUE;
        for (int y : rows) for (int x : columns) {
            var candidate = new HudRenderer.Bounds(x, y, w, h);
            long overlap = 0;
            for (var box : HudRenderer.bounds().values()) {
                int overlapWidth = Math.max(0, Math.min(candidate.x() + w, box.x() + box.width() + 6) - Math.max(candidate.x(), box.x() - 6));
                int overlapHeight = Math.max(0, Math.min(candidate.y() + h, box.y() + box.height() + 6) - Math.max(candidate.y(), box.y() - 6));
                overlap += (long) overlapWidth * overlapHeight;
            }
            if (overlap < score) { score = overlap; best = candidate; }
            if (score == 0) return best;
        }
        return best;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            if (done != null && done.contains(event.x(), event.y())) { onClose(); return true; }
            if (adaptiveButton != null && adaptiveButton.contains(event.x(),event.y())) { interaction.toggleAdaptive(); return true; }
            if (guidesButton != null && guidesButton.contains(event.x(),event.y())) { interaction.toggleGuides(); return true; }
            if (recoverButton != null && recoverButton.contains(event.x(),event.y())) { interaction.recoverPositions(); return true; }
            if (toolbar != null && toolbar.contains(event.x(), event.y())) return true;
        }
        return interaction.click(event, false) || super.mouseClicked(event, doubled);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return interaction.drag(event, width, height) || super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return interaction.release(event) || super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (toolbar != null && toolbar.contains(x,y)) return false;
        return interaction.scroll(x,y,vertical);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (interaction.keyPressed(event,false)) return true;
        return super.keyPressed(event);
    }

    @Override public void onClose() {
        interaction.finish();
        BloodHelperClient.saveConfig();
        minecraft.gui.setScreen(parent);
    }

    @Override public void removed() { interaction.finish(); }

    private ClientConfig.HudPosition position(String key) {
        var config = BloodHelperClient.config();
        return CombatHudModule.editableWidget(key, config).position();
    }
}
