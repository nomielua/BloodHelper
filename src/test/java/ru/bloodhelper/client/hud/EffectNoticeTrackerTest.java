package ru.bloodhelper.client.hud;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.hud.EffectNoticeTracker.Change.*;

class EffectNoticeTrackerTest {
    @Test void LoginAndProfileWarmupNeverAnnounceExistingEffects() {
        var state = new EffectNoticeTracker();
        assertEquals(NONE, state.observe("speed", 200, 0, false, true));
        assertEquals(NONE, state.observe("speed", 220, 0, false, true));
        assertEquals(NONE, state.observe("speed", 219, 0, false, false));
        assertEquals(NONE, state.observe("speed", 218, 0, false, false));
        assertEquals(GRANTED, state.observe("fire_resistance", 200, 0, false, false));
    }

    @Test void TenSecondGrantIsNotRepeatedByTickingOrSmallPacketCorrections() {
        var state = new EffectNoticeTracker();
        assertEquals(GRANTED, state.observe("speed", 200, 0, false, false));
        for (int ticks = 199; ticks >= 180; ticks--)
            assertEquals(NONE, state.observe("speed", ticks, 0, false, false));
        assertEquals(NONE, state.observe("speed", 200, 0, false, false));
        assertEquals(NONE, state.observe("speed", 200, 0, false, false));
        assertEquals("выдано на 10с", EffectNoticeTracker.body(GRANTED, 200, false, "ru"));
        assertEquals("granted for 10s", EffectNoticeTracker.body(GRANTED, 199, false, "en"));
    }

    @Test void ReapplicationAndAmplifierChangeAreClearlyMarkedAsUpdates() {
        var state = new EffectNoticeTracker();
        state.observe("speed", 120, 0, false, false);
        assertEquals(REFRESHED, state.observe("speed", 200, 0, false, false));
        assertEquals(REFRESHED, state.observe("speed", 199, 1, false, false));
        assertEquals(NONE, state.observe("speed", 198, 1, false, false));
        assertEquals("обновлено на 10с", EffectNoticeTracker.body(REFRESHED, 200, false, "ru"));
    }

    @Test void RemovalAndDisableDiscardTheOldCycle() {
        var state = new EffectNoticeTracker();
        state.observe("speed", 200, 0, false, false);
        state.retain(Set.of());
        assertEquals(GRANTED, state.observe("speed", 200, 0, false, false));
        state.clear();
        assertEquals(NONE, state.observe("speed", 200, 0, false, true));
        assertEquals(NONE, state.observe("speed", 199, 0, false, false));
    }

    @Test void InfiniteEffectsUseActualMeaningAndNeverPretendToExpire() {
        var state = new EffectNoticeTracker();
        assertEquals(GRANTED, state.observe("night_vision", -1, 0, true, false));
        assertEquals(NONE, state.observe("night_vision", -1, 0, true, false));
        assertEquals("выдано без ограничения", EffectNoticeTracker.body(GRANTED, -1, true, "ru"));
        assertEquals(REFRESHED, state.observe("night_vision", 200, 0, false, false));
        assertEquals("granted indefinitely", EffectNoticeTracker.body(GRANTED, -1, true, "en"));
        assertEquals("выдано на 107374183с", EffectNoticeTracker.body(GRANTED, Integer.MAX_VALUE, false, "ru"));
    }
}
