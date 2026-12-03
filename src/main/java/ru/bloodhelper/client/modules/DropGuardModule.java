package ru.bloodhelper.client.modules;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.DropGuardSettings;
import ru.bloodhelper.client.gui.UiLanguage;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Cancels the user action before vanilla changes the inventory or sends its drop packet. */
public final class DropGuardModule {
    private static final DropGuardConfirmation<ItemStack> confirmation = new DropGuardConfirmation<>(ItemStack::matches, ItemStack::copy);
    private static final DropGuardInput input = new DropGuardInput();
    private static Object observedPlayer, observedWorld, observedScreen, observedMenu, observedSettings;
    private static int observedSlot = -1;
    private static String observedKey;
    private static long lastNotice = Long.MIN_VALUE;
    private DropGuardModule() {}

    private record Context(Object player, Object world, Object screen, Object menu, Object settings, int slot, int operation) {}
    private static boolean active(Minecraft mc) {
        return BloodHelperClient.config().dropGuard.enabled && mc.player != null && mc.level != null
                && mc.player.isAlive() && !BloodHelperClient.config().dropGuard.protectedItems.isEmpty();
    }
    public static void tick(Minecraft mc) {
        if (!active(mc)) { reset(); return; }
        observeContext(mc);
        confirmation.expire(System.nanoTime());
    }
    private static void observeContext(Minecraft mc) {
        var settings = BloodHelperClient.config().dropGuard;
        String key = mc.options.keyDrop.saveString();
        int slot = mc.player.getInventory().getSelectedSlot();
        if (observedPlayer != mc.player || observedWorld != mc.level || observedScreen != mc.gui.screen()
                || observedMenu != mc.player.containerMenu || observedSettings != settings || observedSlot != slot
                || !java.util.Objects.equals(key, observedKey)) {
            confirmation.reset();
            observedPlayer = mc.player; observedWorld = mc.level; observedScreen = mc.gui.screen();
            observedMenu = mc.player.containerMenu; observedSettings = settings; observedSlot = slot; observedKey = key;
        }
    }
    public static void reset() {
        confirmation.reset(); input.reset(); observedPlayer = observedWorld = observedScreen = observedMenu = observedSettings = null;
        observedSlot = -1; observedKey = null; lastNotice = Long.MIN_VALUE;
    }
    public static void keyInput(Minecraft mc, long window, int action, KeyEvent event) {
        if (!active(mc) || window != mc.getWindow().handle() || !mc.options.keyDrop.matches(event)) return;
        input.event(((long)event.key() << 32) ^ (event.keycode() & 0xffffffffL), action);
    }
    public static void mouseInput(Minecraft mc, long window, MouseButtonInfo info, int action) {
        if (!active(mc) || window != mc.getWindow().handle()) return;
        if (action == com.mojang.blaze3d.platform.InputConstants.RELEASE || mc.gui.screen() instanceof AbstractContainerScreen<?> && (info.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || info.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT)
                || mc.options.keyDrop.matchesMouse(new MouseButtonEvent(0, 0, info)))
            input.event(Long.MIN_VALUE + info.button(), action);
    }
    public static boolean blockSelectedDrop(Minecraft mc, boolean wholeStack) {
        if (!active(mc)) return false;
        return block(mc, mc.player.getMainHandItem(), mc.player.getInventory().getSelectedSlot(), wholeStack ? 1 : 0, null);
    }
    public static boolean blockContainerDrop(Minecraft mc, AbstractContainerMenu menu, Slot slot, int slotId, int button, ContainerInput type) {
        if (!active(mc)) return false;
        // Standard inventory/container and Creative's override both call this before mutation.
        if (type == ContainerInput.THROW && slot != null && slot.hasItem())
            return block(mc, slot.getItem(), slotId, 10 + button, menu);
        if (slotId == -999 && (type == ContainerInput.PICKUP || type == ContainerInput.THROW) && !menu.getCarried().isEmpty())
            return block(mc, menu.getCarried(), -999, 20 + button, menu);
        return false;
    }
    private static boolean block(Minecraft mc, ItemStack stack, int slot, int operation, Object menu) {
        observeContext(mc);
        if (!isProtected(stack)) { confirmation.reset(); return false; }
        long now = System.nanoTime();
        var context = new Context(mc.player, mc.level, mc.gui.screen(), menu, BloodHelperClient.config().dropGuard, slot, operation);
        if (confirmation.confirm(context, stack, input.token(), now)) return false;
        if (lastNotice == Long.MIN_VALUE || now - lastNotice > 700_000_000L) {
            String action = slot == -999 ? tr("Повторите щелчок", "Click again")
                    : tr("Нажмите ", "Press ") + mc.options.keyDrop.getTranslatedKeyMessage().getString() + tr(" ещё раз", " again");
            mc.player.sendOverlayMessage(Component.literal(tr("Drop Guard: предмет защищён. ", "Drop Guard: item protected. ")
                    + action + tr(" в течение 2 с для выбрасывания.", " within 2s to drop.")));
            lastNotice = now;
        }
        return true;
    }
    public static boolean isProtected(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var entry = capture(stack);
        return BloodHelperClient.config().dropGuard.protectedItems.stream().anyMatch(e -> e.key().equals(entry.key()));
    }
    public static DropGuardSettings.Entry capture(ItemStack stack) {
        var customName = stack.get(DataComponents.CUSTOM_NAME);
        var model = stack.get(DataComponents.ITEM_MODEL);
        var customModel = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return new DropGuardSettings.Entry(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                DropGuardSettings.clean(UiLanguage.text(stack.getHoverName()), 160),
                DropGuardSettings.clean(customName == null ? "" : customName.getString(), 512),
                model == null ? "" : model.toString(), customModel == null ? "" : digest(customModel.toString()));
    }
    private static String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    public static boolean add(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var settings = BloodHelperClient.config().dropGuard;
        var entry = capture(stack);
        if (settings.protectedItems.size() >= DropGuardSettings.MAX_ITEMS || settings.protectedItems.stream().anyMatch(e -> e.key().equals(entry.key()))) return false;
        settings.protectedItems.add(entry); confirmation.reset(); BloodHelperClient.saveConfig(); return true;
    }
    public static void openEditor(Screen parent) { Minecraft.getInstance().gui.setScreen(new DropGuardScreen(parent)); }
}
