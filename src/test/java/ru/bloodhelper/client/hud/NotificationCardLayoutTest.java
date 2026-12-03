package ru.bloodhelper.client.hud;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NotificationCardLayoutTest {
    private static final AlertTracker.Notice ITEM = NotificationCardLayout.itemExample("ru", "");
    private static final AlertTracker.Notice ARMOR = new AlertTracker.Notice("armor:chest", "Алмазный нагрудник",
            "осталось 18%", "item:minecraft:diamond_chestplate", 0, 4000);
    private static final AlertTracker.Notice EFFECT = new AlertTracker.Notice("effect:minecraft:speed:granted", "Скорость",
            "выдано на 10с", "effect:minecraft:speed", 0, 4000);
    private static final AlertTracker.Notice READY = new AlertTracker.Notice("feature:cooldownReady:sculk:12", "",
            "Можно использовать", "cooldown:bloodstone:sculk_crossbow", 0, 4000);
    private static final AlertTracker.Notice MENTION = new AlertTracker.Notice("feature:chatMentions:mention", "Упоминание",
            "Вас упомянули в чате", "chat", 0, 4000);

    @Test void everyChannelHasOneSmallRowWithOrWithoutGlobalDetails() {
        for (var notice : List.of(ITEM, ARMOR, EFFECT, READY, MENTION)) {
            for (boolean details : List.of(false, true)) {
                var card = NotificationCardLayout.card(notice, details, 100, 1);
                assertEquals(20, card.height());
                assertEquals(130, card.width());
            }
        }
        assertEquals("Скорость: выдано на 10с", NotificationCardLayout.line(EFFECT));
        assertEquals("Алмазный нагрудник: осталось 18%", NotificationCardLayout.line(ARMOR));
        assertEquals("Можно использовать", NotificationCardLayout.line(READY));
        assertEquals("Вас упомянули в чате", NotificationCardLayout.line(MENTION));
        assertEquals("Осталось 13 шт.", NotificationCardLayout.line(ITEM));
    }

    @Test void multiplayerNamesCannotInjectAnotherLine() {
        var multiline = new AlertTracker.Notice("armor:chest", "Имя\nпредмета\u2028ещё", "осталось\t18%\r\n", "shield", 0, 1);
        assertEquals("Имя предмета ещё: осталось 18%", NotificationCardLayout.line(multiline));
        assertEquals("", NotificationCardLayout.line(new AlertTracker.Notice("test", null, null, null, 0, 1)));
        assertEquals("Тест", NotificationCardLayout.line(new AlertTracker.Notice("test", "Тест", "", "info", 0, 1)));
    }

    @Test void itemCountsRemainLocalizedAndBoundedAtZero() {
        assertEquals("", ITEM.title());
        assertEquals("minecraft:ender_pearl", NotificationCardLayout.itemId(ITEM));
        assertEquals("Осталось 0 шт.", NotificationCardLayout.itemBody(-1, "ru"));
        assertEquals("Remaining: 13", NotificationCardLayout.itemBody(13, "en"));
        assertEquals("Осталось 2147483647 шт.", NotificationCardLayout.itemBody(Integer.MAX_VALUE, "ru"));
    }

    @Test void actualItemEffectAndCustomCooldownPayloadsStayDistinct() {
        assertEquals("minecraft:diamond_chestplate", NotificationCardLayout.itemId(ARMOR));
        assertEquals("minecraft:speed", NotificationCardLayout.payloadId(EFFECT.icon(), "effect:"));
        assertEquals("bloodstone:sculk_crossbow", NotificationCardLayout.payloadId(READY.icon(), "cooldown:"));
        assertEquals("", NotificationCardLayout.itemId(READY));
        assertEquals("", NotificationCardLayout.itemId(EFFECT));
        assertEquals("", NotificationCardLayout.payloadId(EFFECT.icon(), "cooldown:"));
    }

    @Test void malformedOrOversizedIdentifiersNeverEnterTheNativeRenderers() {
        for (String id : List.of("", "minecraft:", "Bad:pearl", "minecraft:pearl with spaces",
                "minecraft:a\nb", "minecraft:pearl:extra", "minecraft:" + "a".repeat(256))) {
            for (String prefix : List.of("item:", "effect:", "cooldown:"))
                assertEquals("", NotificationCardLayout.payloadId(prefix + id, prefix), id);
        }
        assertEquals("", NotificationCardLayout.payloadId(null, "item:"));
        assertEquals("example:tools/pearl", NotificationCardLayout.payloadId("item:example:tools/pearl", "item:"));
    }

    @Test void previewAndExplicitTestMatchLiveSmallRows() {
        for (String prefix : List.of("preview:", "test:")) {
            var example = NotificationCardLayout.itemExample("ru", prefix);
            assertEquals(NotificationCardLayout.line(ITEM), NotificationCardLayout.line(example));
            assertEquals(NotificationCardLayout.card(ITEM, true, 70, 1),
                    NotificationCardLayout.card(example, false, 70, 1));
        }
    }

    @Test void ContentWidthFitsTheBundledFontAndClampsVeryLongServerText() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/bloodhelper/fonts/sfprosemibold.otf")) {
            assertNotNull(stream);
            var font = Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(9f).deriveFont(Map.of(
                    TextAttribute.KERNING, TextAttribute.KERNING_ON, TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
            var context = new FontRenderContext(null, true, true);
            for (var notice : List.of(ITEM, ARMOR, EFFECT, READY, MENTION)) {
                String text = NotificationCardLayout.line(notice);
                char[] chars = text.toCharArray();
                var shaped = font.layoutGlyphVector(context, chars, 0, chars.length, Font.LAYOUT_LEFT_TO_RIGHT);
                int width = (int)Math.ceil(shaped.getGlyphPosition(shaped.getNumGlyphs()).getX());
                var card = NotificationCardLayout.card(notice, true, width, 1);
                assertTrue(card.width() >= 23 + width + 7, text);
                assertEquals(20, card.height());
            }
        }
        assertEquals(214, NotificationCardLayout.card(ITEM, true, Integer.MAX_VALUE, 1).width());
        assertEquals(64, NotificationCardLayout.card(ITEM, true, -1, 1).width());
    }

    @Test void DifferentWidthRowsKeepSelectedAlignmentAndTightSpacing() {
        var cards = List.of(NotificationCardLayout.card(ARMOR, true, 180, 1),
                NotificationCardLayout.card(ITEM, true, 70, 1), NotificationCardLayout.card(EFFECT, true, 120, 1));
        for (String alignment : List.of("LEFT", "CENTER", "RIGHT")) {
            var stack = NotificationCardLayout.stack(cards, alignment);
            assertEquals(210, stack.width());
            assertEquals(66, stack.height());
            assertEquals(List.of(0, 23, 46), stack.cards().stream().map(NotificationCardLayout.Placement::y).toList());
            assertEquals(switch (alignment) { case "CENTER" -> 55; case "RIGHT" -> 110; default -> 0; },
                    stack.cards().get(1).x());
        }
    }

    @Test void liveNoticesShareTheEmptyEditorFrameCenterAtEveryWidth() {
        for (String anchor : List.of("LEFT", "CENTER", "RIGHT")) {
            var placeholder = HudLayout.place(960,540,214,43,.65,.565,.50,anchor,false);
            for (int textWidth : List.of(0,40,90,180,400)) {
                var stack = NotificationCardLayout.stack(List.of(NotificationCardLayout.card(ITEM,true,textWidth,1)), "CENTER", NotificationCardLayout.WIDTH);
                assertEquals(214,stack.width());
                var actual = HudLayout.place(960,540,stack.width(),stack.height(),.65,.565,.50,anchor,false);
                var card=stack.cards().getFirst();
                double cardCenter=actual.x()+(card.x()+card.width()/2.0)*actual.scale();
                assertEquals(placeholder.x()+placeholder.width()/2.0,cardCenter,1.0);
            }
        }
    }

    @Test void animatedEntryAndExitStayInsideDragBoundsAndDoNotOverlap() {
        for (int step = 0; step <= 100; step++) {
            double visibility = step / 100.0;
            var stack = NotificationCardLayout.stack(List.of(
                    NotificationCardLayout.card(ITEM, true, 70, visibility),
                    NotificationCardLayout.card(ARMOR, true, 180, 1 - visibility),
                    NotificationCardLayout.card(EFFECT, true, 120, 1)), "RIGHT");
            int previousBottom = 0;
            for (var placement : stack.cards()) {
                if (placement.clipHeight() <= 0) continue;
                assertTrue(placement.y() >= previousBottom - 1, "Only subpixel rounding may share one boundary pixel");
                assertTrue(placement.x() >= 0);
                assertTrue(placement.x() + placement.width() <= stack.width());
                previousBottom = placement.y() + placement.clipHeight();
                assertTrue(previousBottom <= stack.height());
            }
        }
        var zero = NotificationCardLayout.card(ITEM, true, 70, Double.NaN);
        assertEquals(0, NotificationCardLayout.stack(List.of(zero), "LEFT").height());
        assertEquals(0, NotificationCardLayout.stack(List.of(), "LEFT").height());
    }

    @Test void presentationDoesNotExtendLifetimeOrChangeCrossingAndDedupe() {
        var tracker = new AlertTracker();
        assertFalse(tracker.observe(ITEM.key(), 20, 13));
        assertTrue(tracker.observe(ITEM.key(), 13, 13));
        assertTrue(tracker.push(ITEM.key(), "", ITEM.body(), ITEM.icon(), 1000, 4000, 3));
        assertFalse(tracker.observe(ITEM.key(), 12, 13));
        assertFalse(tracker.push(ITEM.key(), "", NotificationCardLayout.itemBody(12, "ru"), ITEM.icon(), 2000, 4000, 3));
        var card = tracker.snapshot(2000).getFirst();
        assertEquals(1000, card.createdAt());
        assertEquals(5000, card.expiresAt());
        assertEquals("Осталось 12 шт.", NotificationCardLayout.line(card));
        assertTrue(tracker.snapshot(5000).isEmpty());
    }
}
