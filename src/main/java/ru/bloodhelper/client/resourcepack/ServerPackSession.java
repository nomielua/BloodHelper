package ru.bloodhelper.client.resourcepack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Client-thread status only. Vanilla owns the pack files, ordering, downloads and reloads. */
public final class ServerPackSession {
    public enum Phase { LOADING, APPLIED, FAILED }
    public record Counts(int completedPacks, int totalPacks, int failedPacks) {}

    private Object owner;
    private final Map<UUID, Phase> packs = new LinkedHashMap<>();

    public void offer(Object connection, UUID id) {
        if (owner != connection) {
            clear();
            owner = connection;
        }
        // Replacements restart this UUID, without double-counting it or clearing other failures.
        packs.remove(id);
        packs.put(id, Phase.LOADING);
    }

    public void result(Object connection, UUID id, boolean applied) {
        if (owner != connection || !packs.containsKey(id)) return;
        packs.put(id, applied ? Phase.APPLIED : Phase.FAILED);
    }

    public void pop(Object connection, Optional<UUID> id) {
        if (owner != connection) return;
        if (id.isPresent()) packs.remove(id.get());
        else packs.clear();
    }

    public Counts counts() {
        int completed = 0, failed = 0;
        for (Phase phase : packs.values()) {
            if (phase == Phase.APPLIED) completed++;
            else if (phase == Phase.FAILED) failed++;
        }
        return new Counts(completed, packs.size(), failed);
    }

    public void clear() {
        owner = null;
        packs.clear();
    }
}
