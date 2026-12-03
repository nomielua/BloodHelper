package ru.bloodhelper.client.hud;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiLanguage;
import ru.bloodhelper.client.mixin.CooldownInstanceAccessor;
import ru.bloodhelper.client.mixin.ItemCooldownsAccessor;
import ru.bloodhelper.client.modules.CombatStateModule;

public final class CooldownTracker {
    public record Entry(Identifier group, ItemStack item, String label, double seconds, float remaining, boolean known) {}
    public record Snapshot(List<Entry> items, Entry pvp) {}
    private static final Snapshot EMPTY = new Snapshot(List.of(), null);
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = EquipmentSlot.values();
    private static final Map<Identifier, Object> observedCooldowns = new HashMap<>();
    private static Object cachedManager;
    private static int cachedTick, cachedInventoryRevision;
    private static String cachedLanguage, cachedPvpGroup;
    private static boolean cachedPvpEnabled, cachedShowUnknown, cachedItemsEnabled;
    private static Snapshot cached = EMPTY;
    private static Entry combatEntry;

    public static void clearCache() {
        cachedManager = null;
        observedCooldowns.clear();
        cached = EMPTY;
    }

    public static Snapshot snapshot(ClientConfig config) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { clearCache(); return EMPTY; }
        var manager = mc.player.getCooldowns();
        var accessor = (ItemCooldownsAccessor) manager;
        var cooldowns = accessor.bloodhelper$cooldowns();
        Entry pvp = combatEntry(config);
        // Most frames have no cooldowns at all. Do not walk or copy the inventory for them.
        // PvP may outlive Bloodstone's short native indicator; it uses the shared combat clock.
        if (cooldowns.isEmpty() || !config.cooldowns.enabled) {
            cachedManager = null;
            if (!cached.items().isEmpty() || cached.pvp() != pvp)
                cached = pvp == null ? EMPTY : new Snapshot(List.of(), pvp);
            return cached;
        }
        int tick = accessor.bloodhelper$tickCount();
        int inventoryRevision = mc.player.getInventory().getTimesChanged();
        if (cachedManager == manager && cachedTick == tick && cachedInventoryRevision == inventoryRevision
                && cachedPvpEnabled == config.pvpTimerEnabled() && cachedShowUnknown == config.cooldowns.showUnknown
                && cachedItemsEnabled == config.cooldowns.enabled && cached.pvp() == pvp
                && Objects.equals(cachedPvpGroup, config.pvp.cooldownGroup)
                && Objects.equals(cachedLanguage, config.language) && sameCooldowns(cooldowns)) return cached;
        var matchingItems = new HashMap<Identifier, ItemStack>();
        for (ItemStack item : mc.player.getInventory().getNonEquipmentItems()) {
            if (!item.isEmpty()) matchingItems.putIfAbsent(manager.getCooldownGroup(item), item);
        }
        for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
            ItemStack item = mc.player.getItemBySlot(slot);
            if (!item.isEmpty()) matchingItems.putIfAbsent(manager.getCooldownGroup(item), item);
        }
        List<Entry> items = new ArrayList<>();
        for (var value : cooldowns.entrySet()) {
            var cd = (CooldownInstanceAccessor) value.getValue();
            int ticksLeft = cd.bloodhelper$endTime() - tick;
            if (ticksLeft <= 0) continue;
            int duration = Math.max(1, cd.bloodhelper$endTime() - cd.bloodhelper$startTime());
            Identifier group = value.getKey();
            if (config.pvpTimerEnabled() && group.toString().equals(config.pvp.cooldownGroup)) continue;
            ItemStack stack = matchingItems.getOrDefault(group, ItemStack.EMPTY);
            if (stack.isEmpty()) {
                var item = BuiltInRegistries.ITEM.getOptional(group).orElse(null);
                if (item != null && item != Items.AIR) stack = new ItemStack(item);
            }
            boolean known = !stack.isEmpty();
            String label = known ? UiLanguage.text(stack.getHoverName()) : group.getPath();
            Entry entry = new Entry(group, stack, label, ticksLeft / 20.0, Math.clamp((float) ticksLeft / duration, 0, 1), known);
            if (known || config.cooldowns.showUnknown) items.add(entry);
        }
        items.sort(Comparator.comparingDouble(Entry::seconds).thenComparing(e -> e.group().toString()));
        cachedManager = manager;
        cachedTick = tick;
        cachedInventoryRevision = inventoryRevision;
        cachedPvpEnabled = config.pvpTimerEnabled();
        cachedItemsEnabled = config.cooldowns.enabled;
        cachedShowUnknown = config.cooldowns.showUnknown;
        cachedPvpGroup = config.pvp.cooldownGroup;
        cachedLanguage = config.language;
        observedCooldowns.clear();
        observedCooldowns.putAll(cooldowns);
        return cached = new Snapshot(List.copyOf(items), pvp);
    }

    private static Entry combatEntry(ClientConfig config) {
        if (!config.pvpTimerEnabled() || !CombatStateModule.active()) { combatEntry = null; return null; }
        double seconds = CombatStateModule.secondsRemaining();
        float fraction = CombatStateModule.remainingFraction();
        if (combatEntry == null || combatEntry.seconds() != seconds || combatEntry.remaining() != fraction
                || !combatEntry.group().toString().equals(config.pvp.cooldownGroup)) {
            Identifier group = Identifier.tryParse(config.pvp.cooldownGroup);
            if (group == null) return null;
            combatEntry = new Entry(group, ItemStack.EMPTY, "PvP", seconds, fraction, true);
        }
        return combatEntry;
    }

    private static boolean sameCooldowns(Map<Identifier, Object> cooldowns) {
        if (cooldowns.size() != observedCooldowns.size()) return false;
        // Vanilla instances are immutable. addCooldown replaces the instance even in the same
        // tick, so identity catches a refreshed timer that a tick-only cache would miss.
        for (var entry : cooldowns.entrySet())
            if (observedCooldowns.get(entry.getKey()) != entry.getValue()) return false;
        return true;
    }
}
