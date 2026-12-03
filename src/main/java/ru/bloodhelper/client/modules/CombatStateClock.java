package ru.bloodhelper.client.modules;

/** Uses the native tick clock and start signal, including Bloodstone's legacy 15s indicator. */
final class CombatStateClock {
    private int remainingTicks;
    private int durationTicks;
    private long endTick;
    private int lastTick;
    private long indicatorEndTick;
    private boolean correctedIndicator;

    void sample(int nativeTick, int startTick, int endTick) {
        sample(nativeTick, startTick, endTick, false);
    }

    void sample(int nativeTick, int startTick, int nativeEndTick, boolean bloodstone) {
        long duration = (long)nativeEndTick - startTick;
        // Only the known short PvP indicator is corrected. Other server intervals and item
        // cooldowns retain their actual duration. Never restart from the observation time.
        boolean corrected = bloodstone && duration == 300;
        if (corrected) duration = CombatStateModule.BLOODSTONE_PVP_TICKS;
        long remaining = (long)startTick + duration - nativeTick;
        if (startTick > nativeTick || duration <= 0 || duration > Integer.MAX_VALUE
                || remaining <= 0 || remaining > duration) { clear(); return; }
        remainingTicks = (int)remaining;
        durationTicks = (int)duration;
        endTick = (long)startTick + duration;
        lastTick = nativeTick;
        indicatorEndTick = nativeEndTick;
        correctedIndicator = corrected;
    }

    /** Vanilla also sends a zero-duration packet when the short server indicator expires.
     * It must not cut the corrected 30-second combat window in half. A packet may be
     * handled immediately before the player's tick, so allow one tick of ordering drift.
     * Earlier explicit cancellation and all uncorrected/custom groups still end at once. */
    void removed(int nativeTick) {
        if (correctedIndicator && active() && nativeTick >= lastTick
                && (long)nativeTick >= indicatorEndTick - 1) advance(nativeTick);
        else clear();
    }

    /** A 300-tick indicator can expire before the 600-tick PvP window. */
    void advance(int nativeTick) {
        if (!active()) return;
        long remaining = endTick - nativeTick;
        if (nativeTick < lastTick || remaining <= 0) { clear(); return; }
        remainingTicks = (int)remaining;
        lastTick = nativeTick;
    }

    void clear() {
        remainingTicks = 0; durationTicks = 0; endTick = 0; lastTick = 0;
        indicatorEndTick = 0; correctedIndicator = false;
    }
    boolean active() { return remainingTicks > 0; }
    double secondsRemaining() { return remainingTicks / 20.0; }
    float remainingFraction() { return durationTicks == 0 ? 0 : remainingTicks / (float)durationTicks; }
}
