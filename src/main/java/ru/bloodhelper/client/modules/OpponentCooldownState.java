package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Bounded observation cache, using wall time only once to decode a newly received server deadline. */
final class OpponentCooldownState<T> {
    static final int MAX_PLAYERS = 64;
    static final int MAX_ABILITIES_PER_PLAYER = 32;
    // Includes the provider's deliberately long 999999-second cooldowns, while rejecting corrupt epoch values.
    static final long MAX_DURATION_TICKS = 30L * 24 * 60 * 60 * 20;
    private static final long NANOS_PER_TICK = 50_000_000L;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    record PlayerKey(UUID uuid, int entityId) {}
    record Remaining<T>(T value, int seconds) {}
    private record AbilityKey(String itemKey, String abilityKey) {}
    private record Observation<T>(long stamp, long startedNanos, long durationNanos, T value) {}

    private final Map<PlayerKey, LinkedHashMap<AbilityKey, Observation<T>>> players = new LinkedHashMap<>();
    private final UnaryOperator<T> copy;
    private Object world;

    OpponentCooldownState(UnaryOperator<T> copy) { this.copy = Objects.requireNonNull(copy); }

    void world(Object nextWorld) {
        if (world != nextWorld) {
            players.clear();
            world = nextWorld;
        }
    }

    void clear() {
        players.clear();
        world = null;
    }

    void retainPlayers(Set<PlayerKey> aliveAndPresent) {
        players.keySet().removeIf(key -> !aliveAndPresent.contains(key));
    }

    void forgetPlayer(PlayerKey player) { players.remove(player); }

    void observe(PlayerKey player, String itemKey, String abilityKey, long stamp, long epochMillis,
                 long nowNanos, T value) {
        if (world == null || player == null || player.uuid() == null || player.entityId() < 0 || value == null
                || itemKey == null || itemKey.isEmpty() || itemKey.length() > 300
                || abilityKey == null || abilityKey.isEmpty() || abilityKey.length() > 160
                || stamp <= 0 || epochMillis < 0) return;
        long nowTicks = epochMillis / 50;
        // Compare before subtracting, and reject distant future values before converting to nanoseconds.
        if (stamp > nowTicks && stamp - nowTicks > MAX_DURATION_TICKS) return;
        AbilityKey ability = new AbilityKey(itemKey, abilityKey);
        var entries = players.get(player);
        Observation<T> previous = entries == null ? null : entries.get(ability);
        // Equal snapshots must not restart an expired timer or drift when the OS wall clock is adjusted.
        // A lower timestamp is an older observation of the same instance, not a new activation.
        if (previous != null && stamp <= previous.stamp()) return;
        long remainingTicks = stamp > nowTicks ? stamp - nowTicks : 0;
        if (remainingTicks == 0 && previous == null) return;
        if (entries == null) {
            // Entity replacement must not carry timers to the same UUID's new body or to a reused entity id.
            players.keySet().removeIf(key -> key.uuid().equals(player.uuid()) || key.entityId() == player.entityId());
            if (players.size() >= MAX_PLAYERS) players.remove(players.keySet().iterator().next());
            entries = new LinkedHashMap<>();
            players.put(player, entries);
        }
        if (!entries.containsKey(ability) && entries.size() >= MAX_ABILITIES_PER_PLAYER) {
            var expired = entries.entrySet().stream()
                    .filter(entry -> remainingNanos(entry.getValue(), nowNanos) == 0)
                    .map(Map.Entry::getKey).findFirst().orElse(entries.keySet().iterator().next());
            entries.remove(expired);
        }
        entries.put(ability, new Observation<>(stamp, nowNanos, remainingTicks * NANOS_PER_TICK, copy.apply(value)));
    }

    List<Remaining<T>> snapshot(PlayerKey player, long nowNanos) {
        var entries = players.get(player);
        if (entries == null) return List.of();
        List<Remaining<T>> result = new ArrayList<>();
        for (Observation<T> observation : entries.values()) {
            long nanos = remainingNanos(observation, nowNanos);
            if (nanos > 0) result.add(new Remaining<>(copy.apply(observation.value()),
                    (int) ((nanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND)));
        }
        return List.copyOf(result);
    }

    private static long remainingNanos(Observation<?> observation, long nowNanos) {
        // Subtraction is wrap-safe for nanoTime intervals below 292 years.
        long elapsed = nowNanos - observation.startedNanos();
        return observation.durationNanos() - Math.min(observation.durationNanos(), Math.max(0, elapsed));
    }

    int playerCount() { return players.size(); }
    int abilityCount(PlayerKey key) { return players.containsKey(key) ? players.get(key).size() : 0; }
}
