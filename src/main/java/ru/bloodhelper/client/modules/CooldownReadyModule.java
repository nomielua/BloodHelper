package ru.bloodhelper.client.modules;

import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.CooldownReadySettings;
import ru.bloodhelper.client.gui.UiLanguage;
import ru.bloodhelper.client.hud.FeatureAlerts;
import ru.bloodhelper.client.mixin.ItemCooldownsAccessor;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** A ready cue for observed native cooldown cycles belonging to the local player. */
public final class CooldownReadyModule {
    public record Group(String id, String label, boolean selected) {}
    private record Metadata(Component name, ItemStack icon) {}
    private static final CooldownReadyState STATE = new CooldownReadyState();
    private static final LinkedHashMap<String, Metadata> KNOWN = new LinkedHashMap<>();
    private static final EquipmentSlot[] EQUIPMENT = EquipmentSlot.values();
    private static ClientConfig contextConfig, knownConfig;
    private static CooldownReadySettings contextSettings, knownSettings;
    private static Object contextPlayer, contextConnection, knownConnection;
    private static ItemCooldowns contextManager;
    private static long lastSoundAt = Long.MIN_VALUE;
    private static int knownRevision;

    private CooldownReadyModule() {}

    public static void tick(Minecraft client) {
        synchronizeKnownContext(client);
        if (!eligible(client)) { reset(); return; }
        synchronizeContext(client, client.player.getCooldowns());
    }

    public static void reset() {
        if (contextManager != null || STATE.size() != 0) {
            STATE.reset(); FeatureAlerts.clearOwner("cooldownReady");
        }
        contextConfig = null; contextSettings = null; contextPlayer = null;
        contextConnection = null; contextManager = null; lastSoundAt = Long.MIN_VALUE;
        if (!KNOWN.isEmpty()) { KNOWN.clear(); knownRevision++; }
    }

    private static boolean eligible(Minecraft client) {
        return client != null && client.isSameThread() && BloodHelperClient.config().cooldownReady.enabled
                && client.player != null && client.player.isAlive() && !client.player.isRemoved()
                && client.level != null && client.getConnection() != null;
    }

    private static boolean synchronizeContext(Minecraft client, ItemCooldowns manager) {
        var config = BloodHelperClient.config();
        if (contextConfig == config && contextSettings == config.cooldownReady
                && contextPlayer == client.player && contextManager == manager
                && contextConnection == client.getConnection()) return true;
        reset();
        synchronizeKnownContext(client);
        contextConfig = config; contextSettings = config.cooldownReady;
        contextPlayer = client.player; contextManager = manager; contextConnection = client.getConnection();
        return false;
    }

    private static void synchronizeKnownContext(Minecraft client) {
        if (client == null || !client.isSameThread()) return;
        var config = BloodHelperClient.config();
        if (knownConnection != client.getConnection() || knownConfig != config || knownSettings != config.cooldownReady) {
            KNOWN.clear(); knownRevision++; knownConnection = client.getConnection();
            knownConfig = config; knownSettings = config.cooldownReady;
        }
    }

    private static boolean ownActiveManager(ItemCooldowns manager) {
        Minecraft client = Minecraft.getInstance();
        // Integrated server ItemCooldowns execute on another thread; they must never reset or
        // influence the local client's tracker, even when this mod is loaded in single player.
        if (client == null || !client.isSameThread()) return false;
        if (!eligible(client)) { reset(); return false; }
        if (client.player.getCooldowns() != manager) return false;
        synchronizeContext(client, manager);
        return true;
    }

    public static void started(ItemCooldowns manager, Identifier group, int duration) {
        if (!ownActiveManager(manager)) return;
        var config = BloodHelperClient.config();
        String id = group.toString();
        if (id.equals(config.pvp.cooldownGroup)) { STATE.cancelled(id); return; }
        if (duration > 0) discover(Minecraft.getInstance(), manager, group);
        STATE.started(id, ((ItemCooldownsAccessor)manager).bloodhelper$tickCount(), duration,
                config.cooldownReady.minimumSeconds * 20);
    }

    public static void cancelled(ItemCooldowns manager, Identifier group) {
        if (ownActiveManager(manager)) STATE.cancelled(group.toString());
    }

    public static void naturallyEnded(ItemCooldowns manager, Identifier group) {
        if (!ownActiveManager(manager)) return;
        String id = group.toString();
        if (!STATE.naturallyEnded(id, ((ItemCooldownsAccessor)manager).bloodhelper$tickCount())) return;
        var config = BloodHelperClient.config(); var settings = config.cooldownReady;
        if (!settings.accepts(id, config.pvp.cooldownGroup)) return;
        if (observedIcon(id).isEmpty()) discover(Minecraft.getInstance(), manager, group);
        if (settings.notify) FeatureAlerts.push("cooldownReady", id + ":" + ((ItemCooldownsAccessor)manager).bloodhelper$tickCount(),
                label(id), tr(config, "Можно использовать", "Ready to use"), "cooldown:" + id);
        long now = System.nanoTime();
        if (settings.sound && settings.volume > 0
                && (lastSoundAt == Long.MIN_VALUE || now - lastSoundAt >= 800_000_000L)) {
            lastSoundAt = now;
            ru.bloodhelper.client.hud.NotificationSounds.play(Minecraft.getInstance(), ru.bloodhelper.client.config.NotificationSoundSettings.Event.COOLDOWN_READY, 1.3f, (float)settings.volume);
        }
    }

    private static void discover(Minecraft client, ItemCooldowns manager, Identifier group) {
        String id = group.toString();
        Metadata old = KNOWN.get(id);
        ItemStack icon = ItemStack.EMPTY;
        for (EquipmentSlot slot : EQUIPMENT) {
            ItemStack stack = client.player.getItemBySlot(slot);
            if (!stack.isEmpty() && manager.getCooldownGroup(stack).equals(group)) { icon = stack.copyWithCount(1); break; }
        }
        if (icon.isEmpty()) for (ItemStack stack : client.player.getInventory().getNonEquipmentItems()) {
            if (!stack.isEmpty() && manager.getCooldownGroup(stack).equals(group)) { icon = stack.copyWithCount(1); break; }
        }
        // The item may already have been consumed when the cycle ends. Retain the actual
        // observed stack (including custom_model_data/item_model) instead of rebuilding it.
        if (icon.isEmpty() && old != null && !old.icon.isEmpty()) return;
        if (icon.isEmpty()) {
            var item = BuiltInRegistries.ITEM.getOptional(group).orElse(null);
            if (item != null && item != Items.AIR) icon = new ItemStack(item);
        }
        if (old == null && KNOWN.size() >= CooldownReadySettings.MAX_GROUPS)
            KNOWN.remove(KNOWN.keySet().iterator().next());
        Component name = icon.isEmpty() ? null : icon.getHoverName().copy();
        if (old == null || !icon.isEmpty()) { KNOWN.put(id, new Metadata(name, icon)); knownRevision++; }
    }

    /** Read-only renderer access; the stored one-item copy survives use/removal of the source stack. */
    public static ItemStack observedIcon(String group) {
        Metadata metadata = KNOWN.get(group);
        return metadata == null ? ItemStack.EMPTY : metadata.icon;
    }

    private static String label(String id) {
        Metadata metadata = KNOWN.get(id);
        String value = metadata != null && metadata.name != null ? UiLanguage.text(metadata.name).strip() : "";
        return value.isEmpty() ? id : value;
    }

    /** Snapshot created only by the editor; never scans inventory while the feature is disabled. */
    public static List<Group> groups() {
        synchronizeKnownContext(Minecraft.getInstance());
        var config = BloodHelperClient.config();
        var rows = new LinkedHashMap<String, Group>();
        for (String id : config.cooldownReady.selectedGroups)
            if (!id.equals(config.pvp.cooldownGroup)) rows.put(id, new Group(id, label(id), true));
        for (String id : KNOWN.keySet())
            if (!id.equals(config.pvp.cooldownGroup)) rows.putIfAbsent(id, new Group(id, label(id), false));
        return List.copyOf(rows.values());
    }

    public static int knownRevision() { return knownRevision; }

    public static void openScreen(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (eligible(client)) {
            var manager = client.player.getCooldowns();
            for (Identifier group : ((ItemCooldownsAccessor)manager).bloodhelper$cooldowns().keySet())
                if (!group.toString().equals(BloodHelperClient.config().pvp.cooldownGroup)) discover(client, manager, group);
        }
        client.gui.setScreen(new CooldownReadyScreen(parent));
    }
}
