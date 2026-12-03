package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import ru.bloodhelper.client.BloodHelperClient;

/** Client-thread adapter. Ordinary ticks read only local health and the small active-effect list. */
public final class CombatTimelineModule {
    private static final CombatTimelineRecorder RECORDER = new CombatTimelineRecorder();
    private static final ArrayList<CombatTimelineRecorder.EffectState> EFFECTS = new ArrayList<>();
    private static Object connection, player, level, profile;
    private static int options;
    private static boolean wasAlive;
    private CombatTimelineModule() {}

    /** Called before Death Recap's alive-to-dead observer, including applied health packets. */
    public static void tick(Minecraft client) { sample(client, false); }

    private static void sample(Minecraft client, boolean serverRemoval) {
        var config = BloodHelperClient.config();
        var settings = config.combatTimeline;
        if (!config.deathRecap.enabled || !settings.enabled || client.player == null
                || client.level == null || client.getConnection() == null) { reset(); return; }
        boolean alive = client.player.isAlive() && !client.player.isDeadOrDying();
        int nextOptions = settings.windowSeconds * 8 + (settings.showHealth ? 1 : 0)
                + (settings.showEffects ? 2 : 0) + (settings.showTotems ? 4 : 0);
        if (connection != client.getConnection() || player != client.player || level != client.level
                || profile != config || options != nextOptions || (!wasAlive && alive)) {
            reset();
            connection = client.getConnection(); player = client.player; level = client.level;
            profile = config; options = nextOptions;
            if (alive) RECORDER.begin(now(), client.player.getHealth(), client.player.getAbsorptionAmount(),
                    settings.windowSeconds, settings.showHealth, settings.showEffects, settings.showTotems);
        }
        wasAlive = alive;
        if (!RECORDER.active()) return;
        long now = now();
        RECORDER.health(now, client.player.getHealth(), client.player.getAbsorptionAmount());
        // Death cleanup of effects is not reported as a pre-death effect loss.
        if (alive && settings.showEffects) {
            EFFECTS.clear();
            for (var effect : client.player.getActiveEffects())
                EFFECTS.add(new CombatTimelineRecorder.EffectState(effect.getEffect().value().getDescriptionId(),
                        effect.getAmplifier() + 1, effect.getDuration(), effect.isInfiniteDuration()));
            RECORDER.effects(now, EFFECTS, serverRemoval);
            EFFECTS.clear();
        }
    }

    public static void effectsChanged(Minecraft client, boolean serverRemoval) { sample(client, serverRemoval); }

    public static void receiveStatus(Minecraft client, ClientboundEntityEventPacket packet) {
        if (packet.getEventId() != 35 || client.player == null || client.level == null
                || packet.getEntity(client.level) != client.player) return;
        sample(client, false);
        if (player == client.player) RECORDER.totem(now(), packet);
    }

    public static List<CombatTimelineRecorder.Event> freezeForDeath(Object deadPlayer) {
        return deadPlayer == player ? RECORDER.freeze(now()) : List.of();
    }

    public static void reset() {
        // OFF ticks allocate nothing and do not iterate effects or inventory.
        if (player == null && profile == null) return;
        RECORDER.reset(); EFFECTS.clear();
        connection = null; player = null; level = null; profile = null; options = 0; wasAlive = false;
    }
    private static long now() { return System.nanoTime() / 1_000_000L; }
}
