package ru.bloodhelper.client.modules;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.util.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.inventory.InventoryLayoutPlan;
import ru.bloodhelper.client.inventory.InventoryLayoutStore;
import ru.bloodhelper.client.inventory.InventoryLayoutStore.Profile;
import ru.bloodhelper.client.inventory.InventoryUiDrag;
import ru.bloodhelper.client.mixin.ContainerBoundsAccessor;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Inventory, worn armor and offhand templates applied through validated vanilla number-key swaps. */
public final class InventoryProfiles {
    private static State active;
    private static Job job;
    private InventoryProfiles() {}
    private static final class State {
        final AbstractContainerScreen<?> screen;
        final GuiTextField name = new GuiTextField(0, 0, 170, 17, "");
        final InventoryUiDrag drag = new InventoryUiDrag();
        boolean open, validPreview;
        int offset;
        Profile preview;
        ItemStack[] previewItems;
        String message = "", confirmSave = "", confirmDelete = "";
        State(AbstractContainerScreen<?> screen) { this.screen = screen; name.setMaxLength(32); name.setTextSize(10); }
    }
    private static final class Job {
        final State owner;
        final List<InventoryLayoutPlan.Swap> swaps;
        final ItemStack[] expected;
        final boolean[] locks;
        final int missing;
        int index, wait;
        Job(State owner, InventoryLayoutPlan.Plan plan, ItemStack[] expected, boolean[] locks) {
            this.owner = owner; this.swaps = plan.swaps(); this.missing = plan.missing(); this.expected = expected; this.locks = locks;
        }
    }
    private record Box(int x, int y, int w, int h) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }
    public static void attach(Screen screen) {
        if (!BloodHelperClient.config().inventoryProfiles || !(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)) return;
        var container = (AbstractContainerScreen<?>)screen;
        State s = active != null && active.screen == screen ? active : new State(container);
        active = s;
        ScreenEvents.afterExtract(screen).register((owner, g, x, y, delta) -> render(s, g, x, y));
        ScreenEvents.remove(screen).register(owner -> { if (s.drag.end()) BloodHelperClient.saveConfig(); if (active == s) reset(); });
        ScreenMouseEvents.allowMouseClick(screen).register((owner, event) -> !click(s, event));
        ScreenMouseEvents.allowMouseScroll(screen).register((owner, x, y, horizontal, vertical) -> {
            if (!usable(s) || !s.open || !panel(s).has(x, y)) return true;
            if (s.preview == null) s.offset = Math.clamp(s.offset - (int)Math.signum(vertical), 0,
                    Math.max(0, InventoryLayoutStore.profiles().size() - rows(s)));
            return false;
        });
        ScreenMouseEvents.allowMouseDrag(screen).register((owner, event, dx, dy) -> {
            if (SlotLockModule.isDragging(screen)) return true;
            if (s.drag.move(event.x(), event.y(), screen.width, screen.height)) return false;
            return !usable(s) || !s.open || !(s.name.mouseDragged(event, dx, dy) || panel(s).has(event.x(), event.y()));
        });
        ScreenMouseEvents.allowMouseRelease(screen).register((owner, event) -> {
            if (SlotLockModule.isDragging(screen)) return true;
            if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && s.drag.end()) { BloodHelperClient.saveConfig(); return false; }
            return !usable(s) || !s.open || !(s.name.mouseReleased(event) || panel(s).has(event.x(), event.y()));
        });
        ScreenKeyboardEvents.allowKeyPress(screen).register((owner, event) -> !key(s, event));
    }
    private static boolean usable(State s) {
        return s != null && BloodHelperClient.config().inventoryProfiles
                && Minecraft.getInstance().gui.screen() == s.screen && Minecraft.getInstance().player != null;
    }
    private static Box toggle(State s) {
        var b = (ContainerBoundsAccessor)s.screen;
        int x = b.bloodhelper$left() + b.bloodhelper$width() + 5, y = b.bloodhelper$top();
        if (x + 83 > s.screen.width - 3) { x = b.bloodhelper$left() + b.bloodhelper$width() - 83; y -= 20; }
        var position = BloodHelperClient.config().inventoryUi.layoutsButton;
        return avoidEffects(s, new Box(position.x(x, s.screen.width, 83), position.y(y, s.screen.height, 18), 83, 18));
    }
    private static Box panel(State s) {
        var b = (ContainerBoundsAccessor)s.screen;
        int w = Math.min(190, s.screen.width - 8), h = Math.min(244, s.screen.height - 8);
        int x = b.bloodhelper$left() + b.bloodhelper$width() + 5;
        if (x + w > s.screen.width - 4) x = b.bloodhelper$left() - w - 5;
        if (x < 4) x = (s.screen.width - w) / 2;
        var position = BloodHelperClient.config().inventoryUi.layoutsPanel;
        return avoidEffects(s, new Box(position.x(x, s.screen.width, w), position.y(b.bloodhelper$top(), s.screen.height, h), w, h));
    }
    private static Box avoidEffects(State s, Box box) {
        var mc = Minecraft.getInstance();
        int effects = mc.player == null ? 0 : mc.player.getActiveEffects().size();
        var b = (ContainerBoundsAccessor)s.screen;
        var placed = ru.bloodhelper.client.inventory.InventoryOverlayPlacement.avoidEffects(
                box.x,box.y,box.w,box.h,s.screen.width,s.screen.height,
                b.bloodhelper$left(),b.bloodhelper$top(),b.bloodhelper$width(),b.bloodhelper$height(),effects);
        return new Box(placed.x(),placed.y(),box.w,box.h);
    }
    private static int rows(State s) { return Math.max(1, (panel(s).h - 134) / 22); }
    private static void text(GuiGraphicsExtractor g, String text, int x, int y, float size, int width, int color) {
        var font = CustomFont.regular(); font.draw(g, font.ellipsize(text, size, Math.max(0, width)), x, y, size, color);
    }
    private static void button(GuiGraphicsExtractor g, Box b, String label, int mx, int my) {
        int accent = BloodHelperClient.config().accent;
        surface(g, b, 4, b.has(mx, my) ? 0xFF39323A : 0xF31B1B24, accent);
        text(g, label, b.x + 6, b.y + 5, 9, b.w - 12, 0xFFF4EFF2);
    }
    private static void surface(GuiGraphicsExtractor g, Box b, int radius, int fill, int edge) {
        var config=BloodHelperClient.config();
        LiquidGlass.surfaceMenu(g,b.x,b.y,b.w,b.h,radius,ThemeColors.surface(fill),config);
        if (ReGlassCompat.installed() && "LIQUID_GLASS".equals(config.surfaceStyle) && b.h>100)
            UiDraw.roundedSolid(g,b.x,b.y,b.w,b.h,radius,ThemeColors.surface(0x8020242B));
        if (!"OUTLINE".equals(config.surfaceStyle)) UiDraw.outline(g,b.x,b.y,b.w,b.h,radius,UiDraw.alpha(edge,160));
    }
    private static void render(State s, GuiGraphicsExtractor g, int mx, int my) {
        if (!usable(s)) return;
        g.nextStratum();
        if (!s.open) { button(g, toggle(s), tr("Раскладки", "Layouts"), mx, my); grips(g, toggle(s)); return; }
        var b = panel(s);
        surface(g, b, 6, 0xFF15151D, BloodHelperClient.config().accent);
        grips(g, b);
        text(g, tr("Раскладки инвентаря", "Inventory layouts"), b.x + 8, b.y + 8, 10, b.w - 31, 0xFFFFFFFF);
        text(g, "×", b.x + b.w - 17, b.y + 6, 13, 13, 0xFFDDC8D1);
        if (!InventoryLayoutStore.ready()) {
            text(g, tr("Загрузка профилей…", "Loading profiles…"), b.x + 8, b.y + 33, 9, b.w - 16, 0xFFB7B3C2); return;
        }
        if (!InventoryLayoutStore.error().isEmpty()) {
            text(g, tr("Не удалось прочитать профили", "Could not read profiles"), b.x + 8, b.y + 33, 9, b.w - 16, 0xFFFFB69F);
            text(g, InventoryLayoutStore.error(), b.x + 8, b.y + 48, 9, b.w - 16, 0xFFB7B3C2); return;
        }
        if (s.preview != null) renderPreview(s, g, b, mx, my);
        else {
            text(g, tr("ЛКМ — применить · ПКМ — просмотр", "Left: apply · Right: preview"), b.x + 8, b.y + 26, 8, b.w - 16, 0xFFB7B3C2);
            var profiles = InventoryLayoutStore.profiles();
            int rows = rows(s);
            s.offset = Math.clamp(s.offset, 0, Math.max(0, profiles.size() - rows));
            for (int i = 0; i < rows && i + s.offset < profiles.size(); i++)
                button(g, new Box(b.x + 8, b.y + 43 + i * 22, b.w - 16, 20), profiles.get(i + s.offset).name(), mx, my);
            if (profiles.isEmpty()) text(g, tr("Сохрани первую раскладку ниже", "Save your first layout below"), b.x + 8, b.y + 53, 9, b.w - 16, 0xFFB7B3C2);
            if (profiles.size() > rows) text(g, (s.offset + 1) + "–" + Math.min(profiles.size(), s.offset + rows) + " / " + profiles.size()
                    + tr(" · колесо мыши", " · scroll"), b.x + 8, b.y + b.h - 87, 8, b.w - 16, 0xFFB7B3C2);
            s.name.setX(b.x + 11); s.name.setY(b.y + b.h - 69); s.name.setWidth(b.w - 22); s.name.setHeight(17);
            s.name.setHint(tr("Название новой раскладки", "New layout name"));
            surface(g, new Box(b.x + 8, b.y + b.h - 72, b.w - 16, 23), 3, 0xFF24232D, 0xFF54505F);
            s.name.render(g, mx, my, 0);
            String saveLabel = InventoryLayoutStore.named(s.name.getValue()) == null ? tr("Сохранить текущую", "Save current layout")
                    : s.confirmSave.equals(s.name.getValue().strip()) ? tr("Ещё раз — заменить", "Click again to replace") : tr("Обновить раскладку", "Update layout");
            button(g, new Box(b.x + 8, b.y + b.h - 44, b.w - 16, 20), InventoryLayoutStore.busy() ? tr("Сохранение…", "Saving…") : saveLabel, mx, my);
        }
        String status = job != null && job.owner == s ? tr("Раскладываю: ", "Arranging: ") + job.index + "/" + job.swaps.size()
                : InventoryLayoutStore.busy() ? tr("Сохранение…", "Saving…") : s.message;
        text(g, status, b.x + 8, b.y + b.h - 14, 8, b.w - 16, 0xFFD5D0DD);
    }
    private static void renderPreview(State s, GuiGraphicsExtractor g, Box b, int mx, int my) {
        button(g, new Box(b.x + 8, b.y + 23, 48, 18), tr("Назад", "Back"), mx, my);
        text(g, s.preview.name(), b.x + 62, b.y + 28, 9, b.w - 70, 0xFFE8DFEB);
        int cell = Math.min(18, Math.min((b.w - 16) / 9, Math.max(8, (b.h - 119) / 5))), left = b.x + (b.w - 9 * cell) / 2, top = b.y + 51;
        String hover = "";
        for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++) {
            int index = row == 3 ? col : 9 + row * 9 + col;
            int x = left + col * cell, y = top + row * cell + (row == 3 ? 5 : 0);
            g.fill(x, y, x + cell - 1, y + cell - 1, 0xFF35323F);
            ItemStack item = s.previewItems[index];
            if (!item.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate((float)x, (float)y);
                float scale = (cell - 1) / 16f;
                g.pose().scale(scale, scale);
                try { g.item(item, 0, 0); } finally { g.pose().popMatrix(); }
            }
            if (!item.isEmpty() && new Box(x, y, cell, cell).has(mx, my)) hover = item.getHoverName().getString();
        }
        for (int col = 0; col < 5; col++) {
            int index = col == 4 ? 40 : 39 - col;
            int x = left + col * cell, y = top + cell * 4 + 9;
            g.fill(x, y, x + cell - 1, y + cell - 1, 0xFF49404A);
            ItemStack item = s.previewItems.length > index ? s.previewItems[index] : ItemStack.EMPTY;
            if (!item.isEmpty()) {
                g.pose().pushMatrix(); g.pose().translate((float)x, (float)y);
                g.pose().scale((cell - 1) / 16f, (cell - 1) / 16f);
                try { g.item(item, 0, 0); } finally { g.pose().popMatrix(); }
            }
            if (new Box(x, y, cell, cell).has(mx, my)) hover = !item.isEmpty() ? item.getHoverName().getString()
                    : col == 4 ? tr("Вторая рука", "Offhand") : tr("Броня", "Armor");
        }
        text(g, s.validPreview ? hover.isEmpty() ? s.preview.slots().size() == 36
                ? tr("Старая раскладка · экипировка сохраняется", "Legacy layout · equipment kept")
                : tr("Инвентарь, броня и вторая рука", "Inventory, armor and offhand") : hover
                : tr("Предмет недоступен в этой версии", "Item unavailable in this version"), b.x + 8, top + cell * 5 + 13, 8, b.w - 16, 0xFFB7B3C2);
        button(g, new Box(b.x + 8, b.y + b.h - 44, b.w - 91, 20), tr("Применить", "Apply"), mx, my);
        button(g, new Box(b.x + b.w - 77, b.y + b.h - 44, 69, 20), s.confirmDelete.equals(s.preview.id())
                ? tr("Точно?", "Confirm?") : tr("Удалить", "Delete"), mx, my);
    }
    private static boolean click(State s, MouseButtonEvent e) {
        if (!usable(s)) return false;
        // The lock hint is drawn after this panel; its edge handle receives the click on overlap.
        if (SlotLockModule.isDragHandle(s.screen, e)) return false;
        Box handle = s.open ? panel(s) : toggle(s);
        boolean edge = handle.has(e.x(), e.y()) && (e.x() < handle.x + 5 || e.x() >= handle.x + handle.w - 5
                || s.open && (e.y() >= handle.y + handle.h - 4 || e.y() < handle.y + 22 && e.x() < handle.x + handle.w - 24));
        if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && edge) {
            stop(tr("Остановлено", "Stopped")); s.name.setFocused(false);
            s.drag.begin(s.open ? BloodHelperClient.config().inventoryUi.layoutsPanel : BloodHelperClient.config().inventoryUi.layoutsButton,
                    e.x(), e.y(), handle.x, handle.y, handle.w, handle.h);
            return true;
        }
        if (!s.open) {
            if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && toggle(s).has(e.x(), e.y())) { s.open = true; return true; }
            return false;
        }
        var b = panel(s);
        if (!b.has(e.x(), e.y())) { s.name.setFocused(false); stop(tr("Остановлено", "Stopped")); return false; }
        stop(tr("Остановлено", "Stopped"));
        if (new Box(b.x + b.w - 24, b.y, 24, 22).has(e.x(), e.y())) { s.open = false; s.name.setFocused(false); return true; }
        if (!InventoryLayoutStore.ready() || !InventoryLayoutStore.error().isEmpty() || InventoryLayoutStore.busy()) return true;
        if (s.preview != null) {
            if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return true;
            if (new Box(b.x + 8, b.y + 23, 48, 18).has(e.x(), e.y())) { s.preview = null; s.confirmDelete = ""; return true; }
            if (new Box(b.x + 8, b.y + b.h - 44, b.w - 91, 20).has(e.x(), e.y())) start(s, s.preview);
            if (new Box(b.x + b.w - 77, b.y + b.h - 44, 69, 20).has(e.x(), e.y())) {
                if (!s.confirmDelete.equals(s.preview.id())) s.confirmDelete = s.preview.id();
                else InventoryLayoutStore.delete(s.preview, ok -> { s.message = ok ? tr("Раскладка удалена", "Layout deleted") : tr("Не удалось сохранить", "Could not save"); if (ok) s.preview = null; s.confirmDelete = ""; });
            }
            return true;
        }
        if (s.name.mouseClicked(e, false)) return true;
        s.name.setFocused(false);
        if (new Box(b.x + 8, b.y + b.h - 44, b.w - 16, 20).has(e.x(), e.y())) { if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) save(s); return true; }
        var profiles = InventoryLayoutStore.profiles();
        for (int i = 0; i < rows(s) && i + s.offset < profiles.size(); i++)
            if (new Box(b.x + 8, b.y + 43 + i * 22, b.w - 16, 20).has(e.x(), e.y())) {
                Profile p = profiles.get(i + s.offset);
                if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) preview(s, p);
                else if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) start(s, p);
                return true;
            }
        return true;
    }
    private static boolean key(State s, KeyEvent e) {
        if (!usable(s)) return false;
        if (job != null) stop(tr("Остановлено клавишей", "Stopped by key press"));
        if (!s.open) return false;
        if (e.key() == InputConstants.KEY_ESCAPE) {
            if (s.preview != null) { s.preview = null; s.confirmDelete = ""; }
            else { s.open = false; s.name.setFocused(false); }
            return true;
        }
        if (s.preview == null && s.name.isFocused()) {
            if (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) save(s);
            else s.name.keyPressed(e);
            return true;
        }
        return false;
    }
    public static boolean character(CharacterEvent e) {
        return usable(active) && active.open && active.preview == null && active.name.isFocused() && active.name.charTyped(e);
    }
    private static ItemStack[] snapshot() {
        var player = Minecraft.getInstance().player; ItemStack[] result = new ItemStack[41];
        for (int i = 0; i < result.length; i++) result[i] = player.getInventory().getItem(i).copy();
        return result;
    }
    private static boolean[] locks() {
        boolean[] locks = new boolean[41];
        for (int i = 0; i < locks.length; i++) locks[i] = BloodHelperClient.config().slotLocks.locked(i);
        return locks;
    }
    private static void save(State s) {
        if (InventoryLayoutStore.busy()) return;
        String name;
        try { name = InventoryLayoutStore.validName(s.name.getValue()); }
        catch (IllegalArgumentException e) { s.message = tr("Введи название раскладки", "Enter a layout name"); return; }
        if (InventoryLayoutStore.named(name) != null && !s.confirmSave.equals(name)) { s.confirmSave = name; return; }
        if (InventoryLayoutStore.named(name) == null && InventoryLayoutStore.profiles().size() >= InventoryLayoutStore.LIMIT) {
            s.message = tr("Максимум 32 раскладки", "Maximum 32 layouts"); return;
        }
        if (!s.screen.getMenu().getCarried().isEmpty()) { s.message = tr("Сначала положи предмет с курсора", "Put down the cursor item first"); return; }
        try {
            var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            List<JsonElement> slots = new ArrayList<>();
            for (ItemStack item : snapshot()) slots.add(item.isEmpty() ? JsonNull.INSTANCE
                    : ItemStack.CODEC.encodeStart(ops, item.copyWithCount(1)).getOrThrow());
            InventoryLayoutStore.save(name, slots, ok -> { s.message = ok ? tr("Раскладка сохранена", "Layout saved") : tr("Не удалось сохранить", "Could not save"); s.confirmSave = ""; });
        } catch (RuntimeException e) { s.message = tr("Не удалось сохранить предметы", "Could not save items"); }
    }
    private static ItemStack[] decode(Profile profile) {
        var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        ItemStack[] items = new ItemStack[profile.slots().size()];
        for (int i = 0; i < items.length; i++) items[i] = profile.slots().get(i).isJsonNull() ? ItemStack.EMPTY
                : ItemStack.CODEC.parse(ops, profile.slots().get(i)).getOrThrow();
        return items;
    }
    private static void preview(State s, Profile p) {
        s.preview = p; s.confirmDelete = ""; s.name.setFocused(false);
        try { s.previewItems = decode(p); s.validPreview = true; }
        catch (RuntimeException e) { s.previewItems = new ItemStack[41]; Arrays.fill(s.previewItems, ItemStack.EMPTY); s.validPreview = false; }
    }
    private static Map<Integer,Slot> slots(State s) {
        Map<Integer,Slot> result = new HashMap<>();
        for (Slot slot : s.screen.getMenu().slots) {
            int index = SlotLockModule.inventorySlot(slot);
            if (index >= 0 && index < 41 && slot.isActive()) result.put(index, slot);
        }
        return result;
    }
    private static void start(State s, Profile profile) {
        stop(tr("Раскладка недоступна в офлайн-версии", "Inventory layouts are unavailable in the offline edition"));
    }
    private static String result(int missing) {
        return missing == 0 ? tr("Готово · защищённые слоты сохранены", "Done · locked slots preserved")
                : tr("Готово · не выполнено позиций: ", "Done · unfilled positions: ") + missing;
    }
    public static void tick(Minecraft mc) {
        Job j = job; if (j == null) return;
        if (!usable(j.owner) || mc.gameMode == null || mc.player.isSpectator()
                || !j.owner.screen.getMenu().getCarried().isEmpty() || !Arrays.equals(j.locks, locks())) {
            stop(tr("Раскладка остановлена", "Layout stopped")); return;
        }
        ItemStack[] now = snapshot();
        for (int i = 0; i < 41; i++) if (!ItemStack.matches(now[i], j.expected[i])) {
            stop(tr("Инвентарь изменился · остановлено", "Inventory changed · stopped")); return;
        }
        if (j.wait-- > 0) return;
        if (j.index == j.swaps.size()) { j.owner.message = result(j.missing); job = null; return; }
        var swap = j.swaps.get(j.index); var slots = slots(j.owner);
        Slot source = slots.get(swap.slot()), hotbar = slots.get(swap.hotbar());
        ItemStack a = now[swap.slot()], b = now[swap.hotbar()];
        // SWAP on oversized stacks can split/drop items in vanilla; reject those transactions.
        if (slots.size() != 41 || source == null || hotbar == null || !source.mayPickup(mc.player) || !hotbar.mayPickup(mc.player)
                || !b.isEmpty() && (!source.mayPlace(b) || b.getCount() > source.getMaxStackSize(b))
                || !a.isEmpty() && (!hotbar.mayPlace(a) || a.getCount() > hotbar.getMaxStackSize(a))) {
            stop(tr("Этот слот нельзя переставить", "Cannot move this slot")); return;
        }
        j.expected[swap.slot()] = b; j.expected[swap.hotbar()] = a;
        j.index++; j.wait = 2;
    }
    private static void stop(String reason) { if (job != null) { job.owner.message = reason; job = null; } }
    private static void grips(GuiGraphicsExtractor g, Box b) {
        for (int d = -3; d <= 3; d += 3) {
            int y = b.y + b.h / 2 + d;
            g.fill(b.x + 2, y, b.x + 3, y + 1, 0xFF8D7B88);
            g.fill(b.x + b.w - 3, y, b.x + b.w - 2, y + 1, 0xFF8D7B88);
        }
    }
    public static void reset() { stop(tr("Раскладка остановлена", "Layout stopped")); active = null; }
}
