package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** One compact line for every notification channel; owns no triggers or lifetimes. */
final class NotificationCardLayout {
    static final int WIDTH = 214, ITEM_HEIGHT = 20, ITEM_TEXT_X = 23, GAP = 3;
    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final Pattern LINE_BREAKS = Pattern.compile("[\\r\\n\\t\\u0085\\u2028\\u2029]+");

    record Card(int width, int height, double visibility) {
        Card { visibility = Double.isFinite(visibility) ? Math.clamp(visibility, 0, 1) : 0; }
    }
    record Placement(int x, int y, int width, int height, int clipHeight, int inset) {}
    record Stack(int width, int height, List<Placement> cards) {}

    private NotificationCardLayout() {}

    static String itemBody(int count, String language) {
        return "ru".equals(language) ? "Осталось " + Math.max(0, count) + " шт."
                : "Remaining: " + Math.max(0, count);
    }

    /** Item payloads are registry identifiers; custom cooldown stacks have their own resolver. */
    static String itemId(AlertTracker.Notice notice) {
        return payloadId(notice.icon(), "item:");
    }

    static String payloadId(String icon, String prefix) {
        if (icon == null || !icon.startsWith(prefix) || icon.length() > prefix.length() + 256) return "";
        String id = icon.substring(prefix.length());
        return ITEM_ID.matcher(id).matches() ? id : "";
    }

    static String line(AlertTracker.Notice notice) {
        String title = singleLine(notice.title()), body = singleLine(notice.body());
        // Generic group headings add no information to a one-line chat mention.
        if (notice.key().startsWith("feature:chatMentions:")) return body;
        if (title.isEmpty()) return body;
        return body.isEmpty() ? title : title + ": " + body;
    }

    private static String singleLine(String text) {
        return text == null ? "" : LINE_BREAKS.matcher(text).replaceAll(" ").strip();
    }

    static AlertTracker.Notice itemExample(String language, String prefix) {
        return new AlertTracker.Notice(prefix + "item:minecraft:ender_pearl", "", itemBody(13, language),
                "item:minecraft:ender_pearl", 0, 4000);
    }

    static Card card(AlertTracker.Notice notice, boolean details, int textWidth, double visibility) {
        int width = (int)Math.clamp((long)ITEM_TEXT_X + Math.max(0, textWidth) + 7, 64, WIDTH);
        return new Card(width, ITEM_HEIGHT, visibility);
    }

    /** Same visibility-weighted collapse as existing notices, now using each card's own height. */
    static Stack stack(List<Card> cards, String alignment) {
        return stack(cards, alignment, 0);
    }

    /** A fixed editor frame prevents short notices from moving toward the anchor edge. */
    static Stack stack(List<Card> cards, String alignment, int minimumWidth) {
        int width = Math.clamp(minimumWidth, 0, WIDTH);
        double occupied = 0, lastVisibility = 0;
        for (Card card : cards) {
            if (card.visibility() <= 0) continue;
            width = Math.max(width, card.width());
            occupied += (card.height() + GAP) * card.visibility();
            lastVisibility = card.visibility();
        }
        int height = occupied < 1 ? 0 : Math.max(1, (int)Math.ceil(occupied - GAP * lastVisibility));
        var placements = new ArrayList<Placement>(cards.size());
        double cursor = 0;
        for (Card card : cards) {
            int x = switch (alignment) {
                case "RIGHT" -> width - card.width();
                case "CENTER" -> (width - card.width()) / 2;
                default -> 0;
            };
            int y = (int)Math.round(cursor);
            int clip = Math.max(0, Math.min((int)Math.ceil(card.height() * card.visibility()), height - y));
            int inset = (int)Math.round(4 * (1 - card.visibility()));
            placements.add(new Placement(x, y, card.width(), card.height(), clip, inset));
            cursor += (card.height() + GAP) * card.visibility();
        }
        return new Stack(width, height, List.copyOf(placements));
    }
}
