package ru.bloodhelper.client.modules;

import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.PvpEndNotice;
import ru.bloodhelper.client.mixin.CooldownInstanceAccessor;
import ru.bloodhelper.client.mixin.ItemCooldownsAccessor;

/** Shared local PvP state for the timer, combat layout and music ducking. */
public final class CombatStateModule {
    public static final int BLOODSTONE_PVP_SECONDS = 30;
    public static final int BLOODSTONE_PVP_TICKS = BLOODSTONE_PVP_SECONDS * 20;
    private static final CombatStateClock CLOCK = new CombatStateClock();
    private static String configuredGroup;
    private static Identifier group;
    private static Object contextPlayer, contextWorld, contextConnection, contextConfig;

    private CombatStateModule() {}

    /** One map lookup per client tick; never scans inventory, entities or other cooldown groups. */
    public static void tick(Minecraft client) {
        if (client == null || !client.isSameThread()) return;
        var config = BloodHelperClient.config();
        if ((!config.pvpTimerEnabled() && !config.combatLayoutEnabled() && !config.musicDucking.enabled
                && !(config.backgroundAlerts.enabled && config.backgroundAlerts.combat)
                && !(config.combatHud.enabled && config.combatHud.blastLeggings.enabled && config.combatHud.blastLeggings.onlyInCombat))
                || client.player == null || client.level == null || client.getConnection() == null
                || !client.player.isAlive() || client.player.isDeadOrDying() || client.player.isRemoved()) {
            reset(); return;
        }
        if (contextPlayer != client.player || contextWorld != client.level
                || contextConnection != client.getConnection() || contextConfig != config
                || !Objects.equals(configuredGroup, config.pvp.cooldownGroup)) {
            reset();
            contextPlayer = client.player; contextWorld = client.level;
            contextConnection = client.getConnection(); contextConfig = config;
            configuredGroup = config.pvp.cooldownGroup;
            group = configuredGroup == null ? null : Identifier.tryParse(configuredGroup);
        }
        if (!config.pvpTimerEnabled() || !config.pvp.endNotification) PvpEndNotice.clear();
        if (group == null) { CLOCK.clear(); return; }
        var manager = (ItemCooldownsAccessor)client.player.getCooldowns();
        Object cooldown = manager.bloodhelper$cooldowns().get(group);
        boolean wasActive = CLOCK.active();
        if (cooldown == null) CLOCK.advance(manager.bloodhelper$tickCount());
        else {
            var timer = (CooldownInstanceAccessor)cooldown;
            // Damage alone never starts PvP. A server start/refresh supplies the native start
            // tick; the legacy 300-tick Bloodstone indicator represents a 30-second battle.
            CLOCK.sample(manager.bloodhelper$tickCount(), timer.bloodhelper$startTime(), timer.bloodhelper$endTime(),
                    "minecraft:trident".equals(configuredGroup));
        }
        if (CLOCK.active()) PvpEndNotice.clear();
        else if (wasActive) announceEnd();
    }

    /** Server expiry of the short indicator also arrives through removeCooldown. */
    public static void cooldownRemoved(ItemCooldowns manager, Identifier removedGroup) {
        var client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || client.player == null
                || client.player.getCooldowns() != manager || !Objects.equals(group, removedGroup)) return;
        boolean wasActive = CLOCK.active();
        CLOCK.removed(((ItemCooldownsAccessor)manager).bloodhelper$tickCount());
        if (wasActive && !CLOCK.active() && contextPlayer == client.player && contextWorld == client.level
                && contextConnection == client.getConnection() && contextConfig == BloodHelperClient.config()
                && client.player.isAlive() && !client.player.isDeadOrDying() && !client.player.isRemoved()
                && client.level != null && client.getConnection() != null
                && Objects.equals(configuredGroup, BloodHelperClient.config().pvp.cooldownGroup)) announceEnd();
    }

    /** Keep same-tick packet refreshes visible to both the HUD and other consumers. */
    public static void cooldownAdded(ItemCooldowns manager, Identifier addedGroup, int duration) {
        var client = Minecraft.getInstance();
        if (client == null || !client.isSameThread() || client.player == null
                || client.player.getCooldowns() != manager
                || !addedGroup.toString().equals(BloodHelperClient.config().pvp.cooldownGroup)) return;
        if (duration <= 0) cooldownRemoved(manager, addedGroup);
        else tick(client);
    }

    private static void announceEnd() {
        var config = BloodHelperClient.config();
        if (config.pvpTimerEnabled() && config.pvp.endNotification) PvpEndNotice.show();
    }

    public static boolean active() { return CLOCK.active(); }
    public static double secondsRemaining() { return CLOCK.secondsRemaining(); }
    public static float remainingFraction() { return CLOCK.remainingFraction(); }
    public static void reset() {
        CLOCK.clear(); configuredGroup = null; group = null;
        contextPlayer = contextWorld = contextConnection = contextConfig = null;
        PvpEndNotice.clear();
    }
}
