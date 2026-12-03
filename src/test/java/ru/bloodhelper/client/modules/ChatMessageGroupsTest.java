package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatMessageGroupsTest {
    private GuiMessage msg(Component body, int n) { return new GuiMessage(n, body, null, GuiMessageSource.SYSTEM_SERVER, null); }
    private MessageSignature signature(int n) {
        byte[] bytes = new byte[256]; bytes[0] = (byte)n; return new MessageSignature(bytes);
    }
    @Test void messagesFromDifferentSourcesNeverMerge() {
        var groups = new ChatMessageGroups(100);
        Component text = Component.literal("same");
        var first = groups.accept(text, msg(text, 1), null, true).message();
        var local = new GuiMessage(2, text, null, GuiMessageSource.SYSTEM_CLIENT, null);
        var result = groups.accept(text, local, first, true);
        assertFalse(result.replacesPrevious());
        assertEquals(GuiMessageSource.SYSTEM_CLIENT, result.message().source());
    }
    @Test void repeatsReplaceOneEntryAndNeverNestCounters() {
        var groups = new ChatMessageGroups(100);
        Component key = Component.literal("Готово");
        GuiMessage previous = null;
        for (int i = 1; i <= 20; i++) {
            var result = groups.accept(key, msg(Component.literal("[12:00:" + i + "] Готово"), i), previous, true);
            assertEquals(i > 1, result.replacesPrevious()); previous = result.message();
            assertEquals("[12:00:" + i + "] Готово" + (i > 1 ? " (×" + i + ")" : ""), previous.content().getString());
        }
        assertEquals(20, groups.retainedMessages());
    }
    @Test void differentStyleLinkInterveningMessageOrTrustNeverMerge() {
        var groups = new ChatMessageGroups(100);
        Component a = Component.literal("same").withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/a")));
        Component b = Component.literal("same").withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/b")));
        var first = groups.accept(a, msg(a, 1), null, true).message();
        assertFalse(groups.accept(b, msg(b, 2), first, true).replacesPrevious());
        assertFalse(groups.accept(a.copy().withStyle(ChatFormatting.RED), msg(a, 2), first, true).replacesPrevious());
        assertFalse(groups.accept(a, new GuiMessage(2, a, null, GuiMessageSource.SYSTEM_SERVER, GuiMessageTag.system()), first, true).replacesPrevious());
        assertFalse(groups.accept(a, new GuiMessage(2, a, signature(1), GuiMessageSource.PLAYER, null), first, true).replacesPrevious());
        var middle = groups.accept(b, msg(b, 3), first, true).message();
        assertFalse(groups.accept(a, msg(a, 4), middle, true).replacesPrevious());
        assertFalse(groups.accept(a, msg(a, 4), first, false).replacesPrevious());
    }
    @Test void originalEventsAndLatestSignatureArePreservedAndOlderSignaturesCanBeDeleted() {
        var groups = new ChatMessageGroups(100);
        Component key = Component.literal("click").withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("/test")));
        var one = new GuiMessage(1, key, signature(1), GuiMessageSource.PLAYER, null);
        var two = new GuiMessage(2, key.copy(), signature(2), GuiMessageSource.PLAYER, null);
        var first = groups.accept(key, one, null, true).message();
        var second = groups.accept(key, two, first, true).message();
        assertEquals(signature(2), second.signature());
        assertEquals(key.getStyle(), second.content().getSiblings().getFirst().getStyle());
        var messages = new ArrayList<>(List.of(second));
        assertTrue(groups.delete(signature(1), messages));
        assertEquals("click", messages.getFirst().content().getString());
        assertEquals(signature(2), messages.getFirst().signature());
        assertFalse(groups.delete(signature(2), messages)); // Remaining ordinary message uses vanilla deletion.
        assertEquals("click", key.getString());
    }
    @Test void deletingNewestRepeatRetainsOlderSignatureAndTime() {
        var groups = new ChatMessageGroups(100);
        Component key = Component.literal("hi");
        var first = groups.accept(key, new GuiMessage(1, key, signature(1), GuiMessageSource.PLAYER, null), null, true).message();
        var second = groups.accept(key, new GuiMessage(20, key, signature(2), GuiMessageSource.PLAYER, null), first, true).message();
        var messages = new ArrayList<>(List.of(second));
        assertTrue(groups.delete(signature(2), messages));
        assertEquals(signature(1), messages.getFirst().signature());
        assertEquals(1, messages.getFirst().addedTime());
    }
    @Test void wrapperAddedByAnotherChatModDoesNotBreakTheNextRepeat() {
        var groups = new ChatMessageGroups(100);
        Component key = Component.literal("hi");
        var first = groups.accept(key, msg(key, 1), null, true).message();
        var stored = new GuiMessage(1, Component.empty().append(first.content()), first.signature(), first.source(), first.tag());
        groups.rebind(first.content(), stored);
        var second = groups.accept(key, msg(key, 2), stored, true);
        assertTrue(second.replacesPrevious());
        assertEquals("hi (×2)", second.message().content().getString());
        assertEquals(2, groups.retainedMessages());
    }
    @Test void storageAndLongSpamAreBoundedAndSessionClearBreaksRuns() {
        var groups = new ChatMessageGroups(4);
        Component key = Component.literal("hi"); GuiMessage previous = null;
        for (int i = 0; i < 100; i++) {
            previous = groups.accept(key, msg(key, i), previous, true).message();
            assertTrue(groups.retainedMessages() <= 4);
        }
        groups.clear(); assertEquals(0, groups.retainedMessages());
        assertFalse(groups.accept(key, msg(key, 200), previous, true).replacesPrevious());
    }
}
