package ru.bloodhelper.client.hud;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NotificationPolicyTest {
    private static AlertTracker.Notice notice(String key, String title, long time) {
        return new AlertTracker.Notice(key, title, "text", "effects", time, time + 4000);
    }
    @Test void armorAndStockSurviveNewerRoutineUpdatesAcrossChannels() {
        var armor = notice("armor:head", "Helmet", 0);
        var ready = notice("feature:cooldownReady:pearl:1", "Pearl", 10);
        var stock = notice("item:totem", "Totem", 5);
        var effect = notice("effect:speed:granted", "Speed", 20);
        assertEquals(List.of(armor, stock, ready), NotificationPolicy.select(List.of(effect, ready, armor, stock), 3, "en"));
        assertEquals(List.of(armor), NotificationPolicy.select(List.of(effect, ready, armor, stock), 1, "en"));
    }
    @Test void effectWarningsShareOneCardWithoutHidingOtherEventsOrExtendingLifetime() {
        var speed = notice("effect:speed:expires", "Скорость", 1000);
        var strength = notice("effect:strength:expires", "Сила", 1700);
        var grant = notice("effect:jump:granted", "Прыжок", 1500);
        var source = List.of(strength, grant, speed);
        var result = NotificationPolicy.select(source, 4, "ru");
        assertEquals(2, result.size());
        assertEquals("Скорость, Сила: text", NotificationCardLayout.line(result.getFirst()));
        assertEquals(speed.createdAt(), result.getFirst().createdAt());
        assertEquals(speed.expiresAt(), result.getFirst().expiresAt());
        assertTrue(result.contains(grant)); assertEquals(3, source.size());
        assertEquals("Скорость, Сила", NotificationPolicy.select(source, 4, "en").getFirst().title());
    }
    @Test void groupedEffectExpirationsKeepFiveSecondsAndDifferentRemainingTimes() {
        var speed = new AlertTracker.Notice("effect:speed:expires", "Скорость", "осталось 5 с", "effect:speed", 0, 4000);
        var strength = new AlertTracker.Notice("effect:strength:expires", "Сила", "осталось 5 с", "effect:strength", 0, 4000);
        assertEquals("Скорость, Сила: осталось 5 с", NotificationCardLayout.line(NotificationPolicy.select(List.of(speed,strength),3,"ru").getFirst()));
        var late = new AlertTracker.Notice(strength.key(),strength.title(),"осталось 3 с",strength.icon(),100,4000);
        String line = NotificationCardLayout.line(NotificationPolicy.select(List.of(speed,late),3,"ru").getFirst());
        assertTrue(line.contains("Скорость — осталось 5 с")); assertTrue(line.contains("Сила — осталось 3 с"));
    }
    @Test void unrelatedExpirationsAndSingleEffectsKeepTheirOwnTimingAndIcon() {
        var a = notice("effect:speed:expires", "Speed", 0);
        var b = notice("effect:strength:expires", "Strength", 751);
        assertEquals(List.of(b, a), NotificationPolicy.select(List.of(a, b), 4, "en"));
        assertEquals(List.of(a), NotificationPolicy.select(List.of(a), 4, "en"));
    }
    @Test void bufferedWarningsAreNotLostBeforeGroupingAndSelection() {
        var tracker = new AlertTracker();
        tracker.push("armor:head", "Helmet", "10%", "shield", 0, 4000, NotificationPolicy.MAX_PENDING);
        for (int i=0; i<25; i++) tracker.push("effect:"+i+":granted", "", "", "effects", i, 4000, NotificationPolicy.MAX_PENDING);
        assertEquals(NotificationPolicy.MAX_PENDING, tracker.snapshot(25).size());
        assertEquals("armor:head", NotificationPolicy.select(tracker.snapshot(25), 1, "en").getFirst().key());
        assertTrue(tracker.snapshot(4025).isEmpty());
    }
    @Test void newestPeerWinsAndLimitsAreBoundedWithoutMutatingInput() {
        var old = notice("feature:cooldownReady:a", "A", 0);
        var fresh = notice("feature:chatMentions:b", "B", 1);
        assertEquals(List.of(fresh), NotificationPolicy.select(List.of(old, fresh), 1, "en"));
        assertTrue(NotificationPolicy.select(List.of(old), -1, "en").isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> NotificationPolicy.select(List.of(old), 4, "en").clear());
    }
}
