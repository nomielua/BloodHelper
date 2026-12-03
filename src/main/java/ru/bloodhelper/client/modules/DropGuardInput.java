package ru.bloodhelper.client.modules;

import java.util.HashMap;
import java.util.Map;

/** Tracks physical press/release transitions, never keyboard auto-repeat. */
public final class DropGuardInput {
    private final Map<Long, Long> down = new HashMap<>();
    private long serial, token;
    public void event(long input, int action) {
        if (action == 0) { token = down.getOrDefault(input, 0L); down.remove(input); }
        else if (action == 1) token = down.computeIfAbsent(input, ignored -> ++serial);
        else if (action == 2) token = down.getOrDefault(input, 0L);
    }
    public long token() { return token; }
    public void reset() { down.clear(); serial = token = 0; }
}
