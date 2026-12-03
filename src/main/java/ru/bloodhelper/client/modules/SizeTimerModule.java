package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;

/** Reads exclusively Minecraft.player. Other players are never enumerated or rendered. */
public final class SizeTimerModule {
    private static final SizeTimerState STATE = new SizeTimerState();
    private static Object player, world;
    private SizeTimerModule() {}

    public static void tick(Minecraft client) {
        var settings = BloodHelperClient.config().sizeTimer;
        if (!settings.enabled || client.player == null || client.level == null || !client.player.isAlive()
                || client.player.isSpectator()) { reset(); return; }
        if (world != client.level || player != client.player) {
            reset(); world = client.level; player = client.player;
        }
        STATE.observe(client.player.getScale(), client.player.tickCount, settings.enlargedSeconds, settings.reducedSeconds);
    }
    public static SizeTimerState.Snapshot snapshot() {
        var client = Minecraft.getInstance();
        if (!BloodHelperClient.config().sizeTimer.enabled || client.player != player || client.level != world
                || client.player == null || !client.player.isAlive() || client.player.isSpectator()) return null;
        return STATE.snapshot();
    }
    public static void reset() { STATE.reset(); player = world = null; }
}
