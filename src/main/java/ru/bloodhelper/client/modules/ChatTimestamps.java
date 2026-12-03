package ru.bloodhelper.client.modules;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

/** Reads saved component metadata, never estimates an old date from the login time. */
public final class ChatTimestamps {
    private static final String MARKER = "bloodhelper:timestamp:";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    public record Saved(Component display, Component body, Instant instant, boolean chatPatches) {
        public Component mapBody(UnaryOperator<Component> transform) {
            Component changed = transform.apply(body);
            if (changed == body) return display;
            MutableComponent copy = display.copy();
            copy.getSiblings().set(1, changed);
            return copy;
        }
    }
    private ChatTimestamps() {}

    public static Saved read(Component message) {
        Component current = message;
        for (int depth = 0; depth < 8; depth++) {
            if (!(current.getContents() instanceof PlainTextContents text) || !text.text().isEmpty()) return null;
            var parts = current.getSiblings();
            if (parts.size() < 2) return null;
            String insertion = parts.getFirst().getStyle().getInsertion();
            boolean own = insertion != null && insertion.startsWith(MARKER);
            Instant instant = parse(own ? insertion.substring(MARKER.length()) : insertion);
            if (instant != null && (own && parts.size() == 2 || !own && parts.size() == 3))
                return new Saved(current, parts.get(1), instant, !own);
            // Older BloodHelper wrappers had no metadata. Only discard one if a saved
            // timestamp is found inside it; arbitrary text that resembles a clock stays intact.
            if (parts.size() != 2 || !parts.getFirst().getString().matches("\\[\\d{2}:\\d{2}:\\d{2}] ")) return null;
            current = parts.get(1);
        }
        return null;
    }

    /** Old installations disabled Chat Patches' visible clock to avoid duplicate prefixes.
     * Fill that existing slot from its saved date, keeping the original three-part layout. */
    public static Component showSavedClock(Component display, Saved saved, boolean show, int color) {
        if (!show || saved == null || !saved.chatPatches() || !display.getSiblings().getFirst().getString().isBlank()) return display;
        MutableComponent result = display.copy();
        MutableComponent clock = prefix(saved.instant(), color);
        clock.withStyle(style -> style.withInsertion(saved.display().getSiblings().getFirst().getStyle().getInsertion()));
        result.getSiblings().set(0, clock);
        return result;
    }

    private static Instant parse(String value) {
        if (value == null || !value.matches("[0-9]{1,14}")) return null;
        try { return Instant.ofEpochMilli(Long.parseLong(value)); }
        catch (RuntimeException ignored) { return null; }
    }

    public static Instant receivedAt(Saved saved, boolean externalOwner, boolean restoring, Supplier<Instant> clock) {
        if (saved != null) return saved.instant();
        return externalOwner || restoring ? null : clock.get();
    }
    public static String time(Instant instant) { return instant == null ? "—" : TIME.format(instant); }
    public static MutableComponent prefix(Instant instant, int color) {
        return Component.literal("[" + time(instant) + "] ").withStyle(style -> style.withColor(color)
                .withInsertion(MARKER + instant.toEpochMilli())
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(DATE.format(instant)))));
    }
}
