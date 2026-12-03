package ru.bloodhelper.client.resourcepack;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import ru.bloodhelper.client.BloodHelperClient;

/** Handles every pack offered by Bloodstone, using Minecraft's own verified disk cache. */
public final class BloodstoneResourcePack {
    public enum State { DISABLED, WAITING, PRELOADING, CACHED, PRELOAD_ERROR, LOADING, ACTIVE, ERROR }
    public record Snapshot(State state, double progress, String message,
                           int completedPacks, int totalPacks, int failedPacks) {}
    private static final ServerPackSession session = new ServerPackSession();
    private static boolean initialized;

    private BloodstoneResourcePack() {}

    /** Start background preparation without applying packs or reloading resources in the menu. */
    public static void initialize(Path gameDirectory) {
        session.clear();
        BloodstonePackPreloader.initialize(gameDirectory);
        initialized = true;
        settingsChanged();
    }

    public static void settingsChanged() {
        BloodstonePackPreloader.settingsChanged(enabled());
        if (!enabled()) session.clear();
    }

    private static boolean enabled() {
        return initialized && BloodHelperClient.config().resourcePack.enabled;
    }

    public static Snapshot status() {
        if (!enabled()) return new Snapshot(State.DISABLED, 0, "", 0, 0, 0);
        var counts = session.counts();
        int total = counts.totalPacks(), completed = counts.completedPacks(), failed = counts.failedPacks();
        if (total == 0) {
            var preload = BloodstonePackPreloader.status();
            State state = switch (preload.state()) {
                case IDLE -> State.WAITING; case DOWNLOADING -> State.PRELOADING;
                case READY -> State.CACHED; case ERROR -> State.PRELOAD_ERROR;
            };
            return new Snapshot(state, preload.progress(), "", preload.ready(), 2, 2 - preload.ready());
        }
        State state = failed > 0 ? State.ERROR : total == 0 ? State.WAITING
                : completed == total ? State.ACTIVE : State.LOADING;
        return new Snapshot(state, total == 0 ? 0 : completed / (double) total, "", completed, total, failed);
    }

    /** True only when this enabled module takes responsibility for a Bloodstone pack offer. */
    public static boolean offer(Minecraft minecraft, Connection connection, ServerData server,
                                ClientboundResourcePackPushPacket packet) {
        return false;
    }

    public static void feedback(Connection connection, UUID id, PackLoadFeedback.FinalResult result) {
        if (!enabled()) return;
        // Accepted/downloaded is never enough. Only vanilla's successful resource reload is APPLIED.
        // DISCARD/DECLINE are failures too: one failed pack must not hide behind another applied pack.
        session.result(connection, id, result == PackLoadFeedback.FinalResult.APPLIED);
    }

    public static void pop(Connection connection, Optional<UUID> id) {
        if (enabled()) session.pop(connection, id);
    }

    public static void disconnected() { session.clear(); }

    public static void close() {
        BloodstonePackPreloader.close();
        initialized = false;
        session.clear();
    }
}
