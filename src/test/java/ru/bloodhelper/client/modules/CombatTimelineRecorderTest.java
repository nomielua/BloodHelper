package ru.bloodhelper.client.modules;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.CombatTimelineSettings;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.modules.CombatTimelineRecorder.Kind.*;

class CombatTimelineRecorderTest {
    private static CombatTimelineRecorder recorder() {
        var recorder = new CombatTimelineRecorder();
        recorder.begin(1_000, 20, 0, 20, true, true, true);
        recorder.effects(1_000, List.of(), false);
        return recorder;
    }
    private static CombatTimelineRecorder.EffectState speed(int level, int ticks) {
        return new CombatTimelineRecorder.EffectState("effect.minecraft.speed", level, ticks, false);
    }

    @Test void recordsHealthHealingAbsorptionAndDeathInObservedOrder() {
        var recorder = recorder();
        recorder.health(2_000, 14, 4);
        recorder.health(3_000, 18, 2);
        recorder.health(4_000, 0, 0);
        var events = recorder.freeze(4_000);
        assertEquals(List.of(HEALTH_LOSS, ABSORPTION_GAIN, HEALTH_GAIN, ABSORPTION_LOSS,
                HEALTH_LOSS, ABSORPTION_LOSS, DEATH), events.stream().map(CombatTimelineRecorder.Event::kind).toList());
        assertEquals(2_000, events.getFirst().beforeDeathMillis());
        assertEquals(20, events.getFirst().before());
        assertEquals(14, events.getFirst().after());
        assertEquals(0, events.getLast().beforeDeathMillis());
        assertThrows(UnsupportedOperationException.class, () -> events.clear());
        recorder.health(5_000, 20, 0);
        assertSame(events, recorder.freeze(5_000));
    }

    @Test void unchangedTicksAndCountdownsDoNotFloodTheHistory() {
        var recorder = recorder();
        recorder.effects(1_050, List.of(speed(1, 400)), false);
        for (int tick = 1; tick <= 300; tick++) {
            recorder.health(1_050 + tick * 50, 20, 0);
            recorder.effects(1_050 + tick * 50, List.of(speed(1, 400 - tick)), false);
        }
        assertEquals(1, recorder.retainedEvents());
        recorder.effects(16_100, List.of(speed(1, 600)), false);
        assertEquals(1, recorder.retainedEvents());
    }

    @Test void baselineEffectsAreNotFabricatedAsGains() {
        var recorder = new CombatTimelineRecorder();
        recorder.begin(1_000, 20, 0, 20, true, true, true);
        recorder.effects(1_000, List.of(speed(1, 400)), false);
        recorder.effects(1_100, List.of(speed(2, 500)), false);
        var events = recorder.freeze(1_200);
        assertEquals(2, events.size());
        assertEquals(EFFECT_LEVEL, events.getFirst().kind());
        assertEquals(1, events.getFirst().beforeLevel());
        assertEquals(2, events.getFirst().afterLevel());
    }

    @Test void onlyObservedTimerExpiryIsLabelledExpiredAndServerRemovalIsUnknown() {
        var recorder = recorder();
        recorder.effects(1_100, List.of(speed(1, 1)), false);
        recorder.effects(1_150, List.of(), false);
        recorder.effects(1_200, List.of(speed(1, 1)), false);
        recorder.effects(1_250, List.of(), true);
        recorder.effects(1_300, List.of(new CombatTimelineRecorder.EffectState("effect.minecraft.speed", 1, -1, true)), false);
        recorder.effects(1_350, List.of(), false);
        var losses = recorder.freeze(1_400).stream().filter(event -> event.kind() == EFFECT_LOSS).toList();
        assertEquals(List.of(true, false, false), losses.stream().map(CombatTimelineRecorder.Event::observedExpiry).toList());
    }

    @Test void repeatedStatusObjectIsCountedOnceButSeparateTotemsAreNotCoalesced() {
        var recorder = recorder();
        Object first = new Object(), second = new Object();
        recorder.totem(1_100, first);
        recorder.totem(1_100, first);
        recorder.totem(1_100, second);
        assertEquals(List.of(TOTEM, TOTEM, DEATH), recorder.freeze(1_100).stream().map(CombatTimelineRecorder.Event::kind).toList());
    }

    @Test void timeWindowExpiresEventsIncludingDuringQuietTicks() {
        var recorder = recorder();
        recorder.health(1_100, 19, 0);
        recorder.health(21_100, 19, 0);
        assertEquals(1, recorder.retainedEvents());
        recorder.health(21_101, 19, 0);
        assertEquals(0, recorder.retainedEvents());
        assertEquals(List.of(DEATH), recorder.freeze(30_000).stream().map(CombatTimelineRecorder.Event::kind).toList());
    }

    @Test void hardCapIncludesFinalDeathAndKeepsMostRecentObservations() {
        var recorder = recorder();
        for (int i = 0; i < 400; i++) recorder.health(1_001 + i, (i & 1) == 0 ? 18 : 20, 0);
        assertEquals(100, recorder.retainedEvents());
        var frozen = recorder.freeze(1_500);
        assertEquals(100, frozen.size());
        assertEquals(DEATH, frozen.getLast().kind());
        assertEquals(198, frozen.getFirst().beforeDeathMillis());
        assertEquals(0, recorder.retainedEvents());
    }

    @Test void resetAndNewLifeCannotInheritEarlierEvents() {
        var recorder = recorder();
        recorder.health(1_100, 4, 0);
        recorder.reset();
        assertTrue(recorder.freeze(1_200).isEmpty());
        recorder.begin(1_300, 20, 0, 20, true, true, true);
        recorder.health(1_400, 0, 0);
        assertEquals(2, recorder.freeze(1_400).size());
        recorder.begin(1_500, 20, 0, 20, true, true, true);
        assertEquals(List.of(DEATH), recorder.freeze(1_600).stream().map(CombatTimelineRecorder.Event::kind).toList());
    }

    @Test void disabledGroupsDoNotRecordAndBadNumbersCannotPoisonTheBaseline() {
        var recorder = new CombatTimelineRecorder();
        recorder.begin(1_000, 20, 0, 20, false, false, false);
        recorder.health(1_100, 10, 4);
        recorder.effects(1_100, List.of(speed(1, 100)), false);
        recorder.totem(1_100, new Object());
        assertEquals(List.of(DEATH), recorder.freeze(1_200).stream().map(CombatTimelineRecorder.Event::kind).toList());
        recorder.begin(2_000, 20, 0, 20, true, true, true);
        recorder.health(2_100, Float.NaN, Float.POSITIVE_INFINITY);
        recorder.health(2_200, 18, 0);
        assertEquals(20, recorder.freeze(2_200).getFirst().before());
    }

    @Test void sameTimestampObservationsRemainOrderedAndBackwardsTimeDoesNotMakeNegativeOffsets() {
        var recorder = recorder();
        recorder.health(2_000, 10, 0);
        recorder.totem(1_900, new Object());
        recorder.health(2_000, 1, 0);
        var frozen = recorder.freeze(1_500);
        assertEquals(List.of(HEALTH_LOSS, TOTEM, HEALTH_LOSS, DEATH), frozen.stream().map(CombatTimelineRecorder.Event::kind).toList());
        assertTrue(frozen.stream().allMatch(event -> event.beforeDeathMillis() == 0));
    }

    @Test void defaultsAndWindowBoundsAreSafe() {
        var settings = new CombatTimelineSettings();
        assertFalse(settings.enabled); assertEquals(20, settings.windowSeconds);
        settings.windowSeconds = -1; settings.sanitize(); assertEquals(10, settings.windowSeconds);
        settings.windowSeconds = Integer.MAX_VALUE; settings.sanitize(); assertEquals(60, settings.windowSeconds);
    }
}
