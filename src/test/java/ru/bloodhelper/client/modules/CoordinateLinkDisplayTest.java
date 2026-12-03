package ru.bloodhelper.client.modules;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoordinateLinkDisplayTest {
    private record Span(Style style, String text) {}
    private static List<Span> spans(Component component) {
        List<Span> result = new ArrayList<>();
        component.visit((style, text) -> { if (!text.isEmpty()) result.add(new Span(style, text)); return Optional.empty(); }, Style.EMPTY);
        return result;
    }
    private static Component link(Component original) {
        return CoordinateLinkDisplay.apply(original, CoordinateParser.find(original.getString()),
                match -> new ClickEvent.CopyToClipboard("local-test"), Component.literal("Create waypoint"), 0x123456);
    }
    @Test void preservesOriginalAndEffectiveStylesAcrossComponents() {
        var hover = new HoverEvent.ShowText(Component.literal("Original hover"));
        var original = Component.empty().setStyle(Style.EMPTY.withBold(true).withItalic(true).withHoverEvent(hover))
                .append(Component.literal("Meet ").withColor(0xFF0000))
                .append(Component.literal("x:12 ").withColor(0x00FF00))
                .append(Component.literal("y:64 z:-35!").withColor(0x0000FF));
        var before = original.copy(); var linked = link(original);
        assertEquals(before, original); assertEquals(original.getString(), linked.getString());
        assertEquals(4, spans(linked).size());
        for (Span span : spans(linked)) {
            assertTrue(span.style.isBold()); assertTrue(span.style.isItalic()); assertSame(hover, span.style.getHoverEvent());
            if (span.text.contains("x:") || span.text.contains("z:")) {
                assertNotNull(span.style.getClickEvent()); assertTrue(span.style.isUnderlined());
                assertEquals(0x123456, span.style.getColor().getValue());
            } else assertNull(span.style.getClickEvent());
        }
    }
    @Test void existingClickOrInsertionAnywhereInAMatchPreservesWholeOriginal() {
        var url = new ClickEvent.OpenUrl(URI.create("https://example.com"));
        Component clicked = Component.literal("x:1 y:64 z:3").setStyle(Style.EMPTY.withClickEvent(url));
        assertSame(clicked, link(clicked));
        Component partial = Component.empty().append("x:1 ").append(Component.literal("y:64").setStyle(Style.EMPTY.withInsertion("existing"))).append(" z:3");
        assertSame(partial, link(partial));
    }
    @Test void unrelatedLinksAndUnmatchedComponentsRemainUnchanged() {
        var url = new ClickEvent.OpenUrl(URI.create("https://example.com"));
        Component original = Component.empty().append(Component.literal("Site").setStyle(Style.EMPTY.withClickEvent(url)))
                .append(" x:1 z:3");
        var result = link(original);
        assertSame(url, spans(result).getFirst().style.getClickEvent());
        assertNotNull(spans(result).getLast().style.getClickEvent());
        Component plain = Component.literal("Hello world"); assertSame(plain, link(plain));
    }
}
