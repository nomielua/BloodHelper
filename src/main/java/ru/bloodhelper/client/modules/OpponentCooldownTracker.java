package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;

/** Single-player-only item observations. Multiplayer keeps the settings card without tracking. */
public final class OpponentCooldownTracker {
    public enum AbilityIcon { BOOST, TELEPORT, SHADOW, SHIELD, SHRINK, REAP, WAVE, ABILITY }
    public record Entry(ItemStack item, String weaponKey, String abilityKey, AbilityIcon icon, int seconds) {}
    private record IconData(ItemStack item, String weaponKey, String abilityKey, AbilityIcon icon) {
        IconData copy() { return new IconData(item.copy(), weaponKey, abilityKey, icon); }
    }
    private record SlotKey(OpponentCooldownState.PlayerKey player, boolean offhand) {}
    private record SeenStack(Object owner, ItemStack stack, Object customData, Object model) {}
    private static final OpponentCooldownState<IconData> STATE = new OpponentCooldownState<>(IconData::copy);
    private static final Map<SlotKey, SeenStack> SEEN = new LinkedHashMap<>();
    private static Object world;

    private OpponentCooldownTracker() {}

    /** No hostname allowlist: remote servers, Realms and LAN are always decorative. */
    public static boolean available(Minecraft client) {
        if (client == null || client.level == null || client.player == null || client.getConnection() == null) return false;
        var localServer = client.getSingleplayerServer();
        return localServer != null && !localServer.isPublished()
                && client.getConnection().getConnection().isMemoryConnection();
    }

    public static void tick(Minecraft client, ClientConfig config) {
        if (config == null || config.opponentCooldowns == null || !config.opponentCooldownsEnabled()
                || !available(client) || !client.player.isAlive()) {
            clear();
            return;
        }
        if (world != client.level) {
            clear();
            world = client.level;
        }
        STATE.world(client.level);
        var present = new HashSet<OpponentCooldownState.PlayerKey>();
        for (var player : client.level.players()) {
            if (player != client.player && player.isAlive() && !player.isRemoved() && !player.isSpectator())
                present.add(new OpponentCooldownState.PlayerKey(player.getUUID(), player.getId()));
        }
        STATE.retainPlayers(present);
        SEEN.keySet().removeIf(slot -> !present.contains(slot.player()));
        double configuredRange = config.opponentCooldowns.maxDistance;
        double range = Double.isFinite(configuredRange) ? Math.clamp(configuredRange, 4, 128) : 48;
        long epochMillis = System.currentTimeMillis();
        long nowNanos = System.nanoTime();
        for (var player : client.level.players()) {
            var key = new OpponentCooldownState.PlayerKey(player.getUUID(), player.getId());
            if (!present.contains(key) || player.isInvisibleTo(client.player)
                    || player.distanceToSqr(client.player) > range * range) continue;
            observe(new SlotKey(key, false), player, player.getMainHandItem(), epochMillis, nowNanos);
            observe(new SlotKey(key, true), player, player.getOffhandItem(), epochMillis, nowNanos);
        }
    }

    public static void clear() {
        STATE.clear();
        SEEN.clear();
        world = null;
    }

    public static List<Entry> snapshot(UUID playerId, int entityId) {
        var client = Minecraft.getInstance();
        if (!BloodHelperClient.config().opponentCooldownsEnabled() || !available(client)
                || world != client.level) { clear(); return List.of(); }
        if (playerId == null || entityId < 0) return List.of();
        List<Entry> result = new ArrayList<>();
        for (var remaining : STATE.snapshot(new OpponentCooldownState.PlayerKey(playerId, entityId), System.nanoTime())) {
            IconData icon = remaining.value();
            result.add(new Entry(icon.item(), icon.weaponKey(), icon.abilityKey(), icon.icon(), remaining.seconds()));
        }
        return List.copyOf(result);
    }

    private static void observe(SlotKey slot, Object owner, ItemStack stack, long epochMillis, long nowNanos) {
        var player = slot.player();
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        var model = stack.get(DataComponents.ITEM_MODEL);
        SeenStack previous = SEEN.get(slot);
        if (previous != null && previous.owner() != owner) {
            STATE.forgetPlayer(player);
            SEEN.keySet().removeIf(key -> key.player().equals(player));
            previous = null;
        }
        // Equipment packets replace the stack; custom-data components themselves are immutable.
        // Stationary hands therefore do no NBT copying or parsing at the 20 Hz tick rate.
        if (previous != null && previous.stack() == stack && previous.customData() == custom && previous.model() == model) return;
        if (!SEEN.containsKey(slot) && SEEN.size() >= OpponentCooldownState.MAX_PLAYERS * 2)
            SEEN.remove(SEEN.keySet().iterator().next());
        SEEN.put(slot, new SeenStack(owner, stack, custom, model));
        if (stack.isEmpty()) return;
        if (custom == null) return;
        CompoundTag pdc = custom.copyTag().getCompoundOrEmpty("PublicBukkitValues");
        if (pdc.isEmpty() || pdc.size() > LegendaryCooldownData.MAX_METADATA_KEYS) return;
        Map<String, Object> metadata = new LinkedHashMap<>();
        for (var entry : pdc.entrySet()) {
            String key = entry.getKey();
            if (key.length() > 160) continue;
            var tag = entry.getValue();
            if (tag instanceof LongTag number) metadata.put(key, number.longValue());
            else if (tag instanceof ByteTag number) metadata.put(key, number.byteValue());
            else if (tag instanceof StringTag string && string.value().length() <= 128) metadata.put(key, string.value());
            else if (key.equals("bloodstone:uuid") && tag instanceof ByteArrayTag bytes && bytes.size() <= 256)
                metadata.put(key, bytes.getAsByteArray());
        }
        var parsed = LegendaryCooldownData.parse(metadata, model == null ? null : model.toString(),
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (parsed.isEmpty()) return;
        var weapon = parsed.get();
        for (var timer : weapon.timers()) {
            STATE.observe(player, weapon.itemKey(), timer.abilityKey(), timer.deadlineEpochTicks(), epochMillis,
                    nowNanos, new IconData(stack, weapon.weaponKey(), timer.abilityKey(), AbilityIcon.valueOf(timer.icon())));
        }
        // USE_COOLDOWN.seconds is intentionally never read: it is a display group setting, not an ability timer.
    }
}
