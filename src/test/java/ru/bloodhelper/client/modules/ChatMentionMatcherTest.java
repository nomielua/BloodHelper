package ru.bloodhelper.client.modules;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatMentionMatcherTest {
    private static List<ChatMentionMatcher.Range> find(String text) {
        return ChatMentionMatcher.find(text, "Alex", 0, text.length());
    }
    @Test void findsCaseInsensitiveNameAndAtMentionWithWholeUsernameBoundaries() {
        String text = "Alex, привет @aLeX! (ALEX)";
        assertEquals(List.of("Alex", "@aLeX", "ALEX"),
                find(text).stream().map(r -> text.substring(r.start(), r.end())).toList());
        for (String textWithoutMention : List.of("Alexander", "SuperAlex", "Alex_", "_Alex", "Alex42",
                "другAlex", "Alexдруг", "mail@Alex.com", "𐐀Alex", "Alex𐐀"))
            assertTrue(find(textWithoutMention).isEmpty(), textWithoutMention);
    }
    @Test void narrowsMatchingToMessageBodyAndSuppressesOnlyExactConventionalOwnSender() {
        String text = "<Alex> hello there";
        int from = ChatMentionMatcher.systemBodyStart(text);
        assertEquals(7, from);
        assertTrue(ChatMentionMatcher.find(text, "Alex", from, text.length()).isEmpty());
        assertTrue(ChatMentionMatcher.systemIsOwnMessage(text, "alex", from));
        for (String input : List.of("[VIP] <Alex> Alex", "[VIP] Alex: Alex", "Alex » Alex"))
            assertTrue(ChatMentionMatcher.systemIsOwnMessage(input, "Alex", ChatMentionMatcher.systemBodyStart(input)));
        String other = "[Alex] <Other> Alex";
        int otherBody = ChatMentionMatcher.systemBodyStart(other);
        assertFalse(ChatMentionMatcher.systemIsOwnMessage(other, "Alex", otherBody));
        assertEquals("Alex", other.substring(otherBody));
        assertEquals(0, ChatMentionMatcher.systemBodyStart("Welcome back, Alex!"));
    }
    @Test void bloodstoneHeadersDoNotPingTheirOwnAuthor() {
        for (String text : List.of("30 ♥ nomielua: финал бедварс", "[22:15] 30 ♥ nomielua: я щучу",
                "[Global] 30 \uE001 nomielua » @nomielua", "30 ♥ <nomielua> hello")) {
            int body = ChatMentionMatcher.systemBodyStart(text);
            assertTrue(body > 0, text);
            assertTrue(ChatMentionMatcher.systemIsOwnMessage(text, "NoMiELuA", body), text);
        }
        String other = "[nomielua] 30 ♥ Other: @nomielua, hello";
        int body = ChatMentionMatcher.systemBodyStart(other);
        assertFalse(ChatMentionMatcher.systemIsOwnMessage(other, "nomielua", body));
        assertEquals(1, ChatMentionMatcher.find(other, "nomielua", body, other.length()).size());
        for (String plain : List.of("Hello nomielua: how are you?", "@nomielua: hello", "nomielua joined"))
            assertEquals(0, ChatMentionMatcher.systemBodyStart(plain), plain);
    }
    @Test void limitsWorkOnUntrustedInputAndBoundsNumberOfMatches() {
        assertTrue(find("Alex " + "x".repeat(ChatMentionMatcher.MAX_TEXT)).isEmpty());
        assertTrue(ChatMentionMatcher.find("Alex", "", 0, 4).isEmpty());
        assertTrue(ChatMentionMatcher.find("Alex", "Alex", -1, 4).isEmpty());
        assertTrue(ChatMentionMatcher.find("Alex", "Alex", 0, 5).isEmpty());
        assertEquals(64, find("Alex ".repeat(100)).size());
    }
    @Test void throttlesAlertsButAllowsFirstAtZeroAndClearsForNextConnection() {
        ChatMentionAlertGate gate = new ChatMentionAlertGate();
        assertTrue(gate.acquire(0, 3));
        assertFalse(gate.acquire(2999, 3));
        assertTrue(gate.acquire(3000, 3));
        assertFalse(gate.acquire(3001, 3));
        gate.clear();
        assertTrue(gate.acquire(3002, 3));
        assertTrue(gate.acquire(1, 3), "clock rollback must not mute forever");
    }
}
