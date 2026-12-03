package ru.bloodhelper.client.modules;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.SlotLockSettings;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.mixin.ContainerBoundsAccessor;
import ru.bloodhelper.client.mixin.CreativeSlotTargetAccessor;
import ru.bloodhelper.client.mixin.CreativeDestroySlotAccessor;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Rejects user transactions before prediction and packets; server inventory updates remain authoritative. */
public final class SlotLockModule {
    private static Screen selecting;
    private static final ru.bloodhelper.client.inventory.InventoryUiDrag drag = new ru.bloodhelper.client.inventory.InventoryUiDrag();
    private static Screen draggingScreen;
    private static long lastNotice;
    private SlotLockModule() {}
    public static int inventorySlot(Slot slot) {
        if (slot instanceof CreativeSlotTargetAccessor wrapped) slot = wrapped.bloodhelper$target();
        var player = Minecraft.getInstance().player;
        if (player == null || slot == null || slot.container != player.getInventory()) return -1;
        int index = slot.getContainerSlot();
        return SlotLockSettings.valid(index) ? index : -1;
    }
    public static boolean locked(Slot slot) { return BloodHelperClient.config().slotLocks.locked(inventorySlot(slot)); }
    public static boolean selectedLocked() {
        var mc = Minecraft.getInstance();
        return mc.player != null && BloodHelperClient.config().slotLocks.locked(mc.player.getInventory().getSelectedSlot());
    }
    public static boolean block(AbstractContainerMenu menu, Slot slot, int button, ContainerInput type) {
        var mc = Minecraft.getInstance();
        var settings = BloodHelperClient.config().slotLocks;
        if (!settings.enabled || settings.slots.isEmpty() || mc.player == null) return false;
        boolean blocked = locked(slot);
        // Number keys and F can take an item from an entirely different, locked slot.
        if (type == ContainerInput.SWAP) blocked |= settings.locked(button);
        if (type == ContainerInput.PICKUP_ALL && !menu.getCarried().isEmpty()) {
            for (Slot candidate : menu.slots) if (locked(candidate) && candidate.hasItem()
                    && ItemStack.isSameItemSameComponents(candidate.getItem(), menu.getCarried())) { blocked = true; break; }
        }
        // Shift-clicking Creative's trash deletes the entire own inventory.
        if (mc.gui.screen() instanceof CreativeModeInventoryScreen creative && type == ContainerInput.QUICK_MOVE
                && slot != null && slot == ((CreativeDestroySlotAccessor)creative).bloodhelper$destroySlot()) {
            blocked |= settings.slots.stream().anyMatch(i -> !mc.player.getInventory().getItem(i).isEmpty());
        }
        if (blocked) notice();
        return blocked;
    }
    public static void guardSwapKey() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(selectedLocked() || BloodHelperClient.config().slotLocks.locked(40))) return;
        while (mc.options.keySwapOffhand.consumeClick()) notice();
    }
    public static void notice() {
        var player = Minecraft.getInstance().player;
        long now = System.nanoTime();
        if (player != null && (lastNotice == 0 || now - lastNotice > 900_000_000L)) {
            player.sendOverlayMessage(Component.literal(tr("Слот защищён · Alt + ЛКМ в инвентаре снимает замок",
                    "Slot locked · Alt + left click in inventory to unlock")));
            lastNotice = now;
        }
    }
    public static void attach(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return;
        ScreenMouseEvents.allowMouseClick(screen).register((owner, event) -> {
            if (isDragHandle(container, event)) {
                int[] b = hintBounds(container);
                drag.begin(BloodHelperClient.config().inventoryUi.slotLocks, event.x(), event.y(), b[0], b[1], b[2], b[3]);
                draggingScreen = screen; return false;
            }
            return !select(container, event);
        });
        ScreenMouseEvents.allowMouseDrag(screen).register((owner, event, dx, dy) -> {
            if (draggingScreen == screen && drag.move(event.x(), event.y(), screen.width, screen.height)) return false;
            return selecting != screen;
        });
        ScreenMouseEvents.allowMouseRelease(screen).register((owner, event) -> {
            if (draggingScreen == screen && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && drag.end()) {
                draggingScreen = null; BloodHelperClient.saveConfig(); return false;
            }
            if (selecting == screen && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) { selecting = null; return false; }
            return true;
        });
        ScreenEvents.remove(screen).register(owner -> {
            if (selecting == screen) selecting = null;
            if (draggingScreen == screen) { if (drag.end()) BloodHelperClient.saveConfig(); draggingScreen = null; }
        });
        ScreenEvents.afterExtract(screen).register((owner, graphics, x, y, delta) -> hint(container, graphics));
    }
    public static boolean select(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        if (!BloodHelperClient.config().slotLocks.enabled || event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !event.hasAltDown()) return false;
        var bounds = (ContainerBoundsAccessor)screen;
        double x = event.x() - bounds.bloodhelper$left(), y = event.y() - bounds.bloodhelper$top();
        for (Slot slot : screen.getMenu().slots) if (slot.isActive() && x >= slot.x && x < slot.x + 16 && y >= slot.y && y < slot.y + 16) {
            int index = inventorySlot(slot);
            if (index < 0) return false;
            BloodHelperClient.config().slotLocks.toggle(index);
            BloodHelperClient.saveConfig(); selecting = screen; return true;
        }
        return false;
    }
    public static void renderSlot(GuiGraphicsExtractor g, Slot slot) {
        if (!slot.isActive() || !locked(slot)) return;
        int x = slot.x, y = slot.y, gold = 0xFFFFCE70;
        g.fill(x, y, x + 16, y + 1, gold); g.fill(x, y + 15, x + 16, y + 16, gold);
        g.fill(x, y, x + 1, y + 16, gold); g.fill(x + 15, y, x + 16, y + 16, gold);
        g.fill(x + 10, y + 1, x + 16, y + 8, 0xE5222228);
        g.fill(x + 12, y + 2, x + 15, y + 3, gold);
        g.fill(x + 11, y + 3, x + 12, y + 5, gold); g.fill(x + 14, y + 3, x + 15, y + 5, gold);
        g.fill(x + 11, y + 5, x + 15, y + 8, gold);
    }
    private static void hint(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
        if (!BloodHelperClient.config().slotLocks.enabled || !BloodHelperClient.config().slotLocks.showHint) return;
        g.nextStratum();
        String text = tr("Alt + ЛКМ по слоту — замок", "Alt + left click a slot to lock");
        int[] b = hintBounds(screen); int x = b[0], y = b[1];
        ru.bloodhelper.client.gui.LiquidGlass.surfaceMenu(g,x,y,b[2],b[3],4,
                ru.bloodhelper.client.gui.ThemeColors.surface(0xDE19191D),BloodHelperClient.config());
        CustomFont.regular().draw(g, text, x + 7, y + 3, 9, 0xFFFFCE70);
        for (int d = 3; d <= 9; d += 3) {
            g.fill(x + 2, y + d, x + 3, y + d + 1, 0xFFAA9569);
            g.fill(x + b[2] - 3, y + d, x + b[2] - 2, y + d + 1, 0xFFAA9569);
        }
    }
    public static int[] tooltipHintBounds(Screen screen) {
        return BloodHelperClient.config().slotLocks.enabled && BloodHelperClient.config().slotLocks.showHint && screen instanceof AbstractContainerScreen<?> container
                ? hintBounds(container) : null;
    }
    private static int[] hintBounds(AbstractContainerScreen<?> screen) {
        var b = (ContainerBoundsAccessor)screen;
        int width = (int)Math.ceil(CustomFont.regular().width(tr("Alt + ЛКМ по слоту — замок", "Alt + left click a slot to lock"), 9)) + 14;
        var p = BloodHelperClient.config().inventoryUi.slotLocks;
        return new int[]{p.x(b.bloodhelper$left() - 3, screen.width, width),
                p.y(b.bloodhelper$top() + b.bloodhelper$height() + 3, screen.height, 15), width, 15};
    }
    public static boolean isDragging(Screen screen) {
        return draggingScreen == screen && drag.active();
    }
    public static boolean isDragHandle(AbstractContainerScreen<?> screen, MouseButtonEvent event) {
        if (!BloodHelperClient.config().slotLocks.enabled || !BloodHelperClient.config().slotLocks.showHint || event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
        int[] b = hintBounds(screen);
        return event.x() >= b[0] && event.x() < b[0] + b[2] && event.y() >= b[1] && event.y() < b[1] + b[3]
                && (event.x() < b[0] + 5 || event.x() >= b[0] + b[2] - 5);
    }
}
