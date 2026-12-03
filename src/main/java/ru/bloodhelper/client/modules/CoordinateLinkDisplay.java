package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Display-only copies; existing interactions and the signed source component stay intact. */
public final class CoordinateLinkDisplay {
    private record Span(int start, String text, Style style) {
        int end() { return start + text.length(); }
    }
    private CoordinateLinkDisplay() {}

    public static Component apply(Component original, List<CoordinateParser.Coordinate> matches,
                                  Function<CoordinateParser.Coordinate, ClickEvent> eventFactory,
                                  Component hover, int rgb) {
        if (matches.isEmpty()) return original;
        String expected = original.getString(CoordinateParser.MAX_TEXT + 1);
        if (expected.length() > CoordinateParser.MAX_TEXT) return original;
        List<Span> spans = new ArrayList<>();
        StringBuilder plain = new StringBuilder();
        original.visit((style, text) -> {
            spans.add(new Span(plain.length(), text, style)); plain.append(text); return Optional.empty();
        }, Style.EMPTY);
        if (!plain.toString().equals(expected)) return original;
        List<CoordinateParser.Coordinate> safe = matches.stream().filter(match -> spans.stream().noneMatch(span ->
                span.start < match.end() && span.end() > match.start()
                        && (span.style.getClickEvent() != null || span.style.getInsertion() != null))).toList();
        if (safe.isEmpty()) return original;
        List<ClickEvent> events = safe.stream().map(eventFactory).toList();
        MutableComponent result = Component.empty();
        int matchIndex = 0;
        for (Span span : spans) {
            int local = 0;
            while (local < span.text.length()) {
                int absolute = span.start + local;
                while (matchIndex < safe.size() && safe.get(matchIndex).end() <= absolute) matchIndex++;
                var match = matchIndex < safe.size() ? safe.get(matchIndex) : null;
                boolean inside = match != null && absolute >= match.start() && absolute < match.end();
                int boundary = match == null ? span.end() : inside ? match.end() : match.start();
                int end = Math.min(span.text.length(), boundary - span.start);
                if (end <= local) return original;
                Style style = span.style;
                if (inside) {
                    style = style.withClickEvent(events.get(matchIndex)).withUnderlined(true).withColor(rgb & 0xFFFFFF);
                    // Preserve an existing item/player hover rather than silently replacing it.
                    if (style.getHoverEvent() == null) style = style.withHoverEvent(new HoverEvent.ShowText(hover));
                }
                result.append(Component.literal(span.text.substring(local, end)).setStyle(style));
                local = end;
            }
        }
        return result;
    }
}
