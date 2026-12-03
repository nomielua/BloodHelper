package ru.bloodhelper.client.modules;

import com.mojang.serialization.JsonOps;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ClickEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatTimestampsTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrapCodecs() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }
    private Component saved(Instant when, String body) {
        return Component.empty().append(Component.literal("[12:34:56] ").withStyle(s -> s.withInsertion("" + when.toEpochMilli())))
                .append(Component.literal(body)).append(Component.empty());
    }
    private Component roundTrip(Component message) {
        var json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, message).getOrThrow();
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }
    @Test void restoredMessagesRetainDifferentOriginalDatesAfterSerialization() {
        var old = Instant.parse("2026-10-18T04:12:36Z"); var later = old.plusSeconds(3600);
        var clock = new AtomicInteger();
        for (Instant time : new Instant[]{old, later}) {
            var read = ChatTimestamps.read(roundTrip(saved(time, "message")));
            assertNotNull(read); assertTrue(read.chatPatches());
            assertEquals(time, ChatTimestamps.receivedAt(read, true, true, () -> { clock.incrementAndGet(); return Instant.now(); }));
            assertEquals("message", read.body().getString());
        }
        assertEquals(0, clock.get());
    }
    @Test void originalModMetadataSurvivesBodyDecorationsAndNoSecondTimestampAppears() {
        var original = saved(Instant.parse("2026-10-18T04:12:36Z"), "coords");
        var read = ChatTimestamps.read(original);
        var modified = read.mapBody(body -> body.copy().withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/example"))));
        assertEquals(3, modified.getSiblings().size());
        assertEquals(original.getSiblings().getFirst(), modified.getSiblings().getFirst());
        assertEquals(original.getString(), modified.getString());
        assertNull(original.getSiblings().get(1).getStyle().getClickEvent());
        assertEquals(read.instant(), ChatTimestamps.read(roundTrip(modified)).instant());
    }
    @Test void legacyWrongOuterTimestampIsRemovedOnlyWhenInnerDateExists() {
        var nativeMessage = saved(Instant.parse("2026-10-18T04:12:36Z"), "old message");
        var wrong = Component.empty().append("[23:59:59] ").append(nativeMessage);
        assertSame(nativeMessage, ChatTimestamps.read(wrong).display());
        assertNull(ChatTimestamps.read(Component.empty().append("[23:59:59] ").append("ordinary text")));
    }
    @Test void ourSavedPrefixSurvivesAnotherModsHistorySerialization() {
        var time = Instant.parse("2026-10-18T04:12:36Z");
        var original = Component.empty().append(ChatTimestamps.prefix(time, 0xFF1234)).append("body");
        var read = ChatTimestamps.read(roundTrip(original));
        assertEquals(time, read.instant()); assertFalse(read.chatPatches());
        assertNotNull(read.display().getSiblings().getFirst().getStyle().getHoverEvent());
    }
    @Test void restoredMessagesWithNoDateNeverGetLoginTime() {
        assertNull(ChatTimestamps.receivedAt(null, true, false, () -> { fail("must not read clock"); return null; }));
        assertNull(ChatTimestamps.receivedAt(null, false, true, () -> { fail("must not read clock"); return null; }));
        assertEquals("—", ChatTimestamps.time(null));
        ChatHistory<String> history = new ChatHistory<>(2);
        history.add("old", "old", null, null);
        assertNull(history.rows("", false).getFirst().latest().receivedAt());
    }
    @Test void previouslyHiddenNativeClockBecomesVisibleUsingTheOldDateInsideItsExistingSlot() {
        Instant old = Instant.parse("2026-10-18T04:12:36Z");
        Component nativeMessage = Component.empty().append(Component.empty().withStyle(s -> s.withInsertion("" + old.toEpochMilli())))
                .append("message").append(Component.empty());
        var metadata = ChatTimestamps.read(nativeMessage);
        Component shown = ChatTimestamps.showSavedClock(nativeMessage, metadata, true, 0x112233);
        assertEquals(3, shown.getSiblings().size());
        assertEquals("[" + ChatTimestamps.time(old) + "] message", shown.getString());
        assertEquals(old, ChatTimestamps.read(roundTrip(shown)).instant());
        assertTrue(nativeMessage.getSiblings().getFirst().getString().isEmpty());
        assertSame(nativeMessage, ChatTimestamps.showSavedClock(nativeMessage, metadata, false, 0));
        assertSame(shown, ChatTimestamps.showSavedClock(shown, ChatTimestamps.read(shown), true, 0));
    }
    @Test void freshUnownedMessageUsesActualReceiptTime() {
        Instant now = Instant.parse("2026-10-21T12:34:00Z");
        assertEquals(now, ChatTimestamps.receivedAt(null, false, false, () -> now));
    }
    @Test void arbitraryTextNumbersAndBrokenMetadataAreNotInterpretedAsDates() {
        assertNull(ChatTimestamps.read(Component.literal("[12:34:56] just text")));
        assertNull(ChatTimestamps.read(Component.empty().append(Component.literal("id").withStyle(s -> s.withInsertion("999999999999999999999"))).append("text").append("")));
        assertNull(ChatTimestamps.read(Component.literal("not an empty root").append("1").append("2").append("3")));
    }
}
