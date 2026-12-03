package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatMentionHighlightTest {
    record Span(Style style, String text) {}
    private static List<Span> spans(Component component) {
        List<Span> result = new ArrayList<>();
        component.visit((style, text) -> { if (!text.isEmpty()) result.add(new Span(style, text)); return Optional.empty(); }, Style.EMPTY);
        return result;
    }
    @Test void highlightsAcrossStyleBoundariesAndRetainsInheritedInteractionsAndOriginalComponent() {
        var click = new ClickEvent.RunCommand("/msg Alex ");
        var hover = new HoverEvent.ShowText(Component.literal("Original hover"));
        var style = Style.EMPTY.withItalic(true).withClickEvent(click).withHoverEvent(hover).withInsertion("Alex");
        var original = Component.empty().setStyle(style)
                .append(Component.literal("Hello ").withColor(0xABCDEF))
                .append(Component.literal("Al").withColor(0x00FF00))
                .append(Component.literal("ex!").withColor(0x0000FF));
        Component before = original.copy();
        var ranges = ChatMentionMatcher.find(original.getString(), "Alex", 0, original.getString().length());
        Component highlighted = ChatMentionHighlight.apply(original, ranges, 0xFFDDAA);
        assertEquals(original.getString(), highlighted.getString());
        assertEquals(before, original);
        assertNotSame(original, highlighted);
        List<Span> spans = spans(highlighted);
        assertEquals(List.of("Hello ", "Al", "ex", "!"), spans.stream().map(Span::text).toList());
        assertEquals(List.of(0xABCDEF, 0xFFDDAA, 0xFFDDAA, 0x0000FF), spans.stream().map(s -> s.style.getColor().getValue()).toList());
        assertFalse(spans.getFirst().style.isBold());
        assertTrue(spans.get(1).style.isBold());
        assertTrue(spans.get(2).style.isBold());
        assertFalse(spans.getLast().style.isBold());
        for (Span span : spans) {
            assertTrue(span.style.isItalic());
            assertEquals(click, span.style.getClickEvent());
            assertEquals(hover, span.style.getHoverEvent());
            assertEquals("Alex", span.style.getInsertion());
        }
    }
    @Test void noMatchAndInvalidRangesReturnTheExactOriginalWithoutRebuildingIt() {
        Component original = Component.literal("Alex");
        assertSame(original, ChatMentionHighlight.apply(original, List.of(), 0));
        assertSame(original, ChatMentionHighlight.apply(original, List.of(new ChatMentionMatcher.Range(-1, 2)), 0));
        assertSame(original, ChatMentionHighlight.apply(original, List.of(new ChatMentionMatcher.Range(0, 5)), 0));
    }
    @Test void preservesTranslatedVisibleTextAndOnlyChangesTheMatchedName() {
        Component original = Component.translatableWithFallback("test.mention.unregistered", "Hello %s!", Component.literal("Alex").withColor(0xAABBCC));
        String text = original.getString();
        Component result = ChatMentionHighlight.apply(original, ChatMentionMatcher.find(text, "Alex", 0, text.length()), 0x123456);
        assertEquals(text, result.getString());
        assertEquals(0xAABBCC, ((Component)((net.minecraft.network.chat.contents.TranslatableContents)original.getContents()).getArgs()[0]).getStyle().getColor().getValue());
        assertTrue(spans(result).stream().anyMatch(s -> s.text.equals("Alex") && s.style.getColor().getValue() == 0x123456));
    }
}
