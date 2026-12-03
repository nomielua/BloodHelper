package ru.bloodhelper.client.circles;

import ru.bloodhelper.client.circles.DominantColor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IconTextRewriterTest {
    private final IconTextRewriter rewriter = new IconTextRewriter((style, cp) -> 0x33AAEE);

    @Test
    void leavesOrdinaryTextAndMissingGlyphsUnchanged() {
        Component ordinary = Component.literal("TukisgDev 😀");
        assertSame(ordinary, rewriter.rewrite(ordinary));
        assertNull(rewriter.rewrite(null));
        Component missing = Component.literal("\uE001 Player");
        assertSame(missing, new IconTextRewriter((style, cp) -> DominantColor.UNKNOWN).rewrite(missing));
    }

    @Test
    void preservesSiblingStylesAndInheritedInteractionsWithoutMutatingInput() {
        Style parent = Style.EMPTY.withColor(0xFFCC00).withBold(true)
                .withClickEvent(new ClickEvent.SuggestCommand("/msg TukisgDev "));
        Component original = Component.literal("[Team] ").setStyle(parent)
                .append(Component.literal("\uE002").withStyle(style -> style.withItalic(true)))
                .append(Component.literal(" TukisgDev").withStyle(style -> style.withColor(0x22FF44)));
        Component result = rewriter.rewrite(original);
        assertEquals("[Team] ● TukisgDev", result.getString());
        assertEquals("[Team] \uE002 TukisgDev", original.getString());
        List<Run> runs = runs(result);
        assertEquals(3, runs.size());
        assertEquals(0xFFCC00, runs.get(0).style.getColor().getValue());
        assertFalse(runs.get(1).style.isBold());
        assertFalse(runs.get(1).style.isItalic());
        assertEquals(parent.getClickEvent(), runs.get(1).style.getClickEvent());
        assertEquals(FontDescription.DEFAULT, runs.get(1).style.getFont());
        assertEquals(0x33AAEE, runs.get(1).style.getColor().getValue());
        assertEquals(0x22FF44, runs.get(2).style.getColor().getValue());
        assertTrue(runs.get(2).style.isBold());
        assertEquals(FontDescription.DEFAULT, runs.get(2).style.getFont());
    }

    @Test
    void resolvesIconsWithTheirOwnFontAndEffectiveColor() {
        FontDescription.Resource custom = new FontDescription.Resource(Identifier.fromNamespaceAndPath("server", "roles"));
        AtomicInteger calls = new AtomicInteger();
        IconTextRewriter resolver = new IconTextRewriter((style, cp) -> {
            assertEquals(custom, style.getFont());
            assertEquals(0x33AA55, style.getColor().getValue());
            calls.incrementAndGet();
            return 0x112233;
        });
        Component input = Component.literal("\uE001 user").setStyle(Style.EMPTY.withFont(custom).withColor(0x33AA55));
        Component result = resolver.rewrite(input);
        assertEquals("● user", result.getString());
        assertEquals(FontDescription.DEFAULT, runs(result).getFirst().style.getFont());
        assertEquals(custom, runs(result).getLast().style.getFont());
        assertEquals(1, calls.get());
    }

    @Test
    void preservesLegacyFormattingAcrossTheReplacement() {
        Component result = rewriter.rewrite(Component.literal("§cRed \uE000 §aGreen"));
        List<Run> runs = runs(result);
        assertEquals("Red ● Green", result.getString());
        assertEquals(0xFF5555, runs.getFirst().style.getColor().getValue());
        assertEquals(0x55FF55, runs.getLast().style.getColor().getValue());
    }

    @Test
    void handlesSupplementaryPrivateUseCodePointsAndEmoji() {
        String supplementary = new String(Character.toChars(0xF0001));
        assertEquals("😀●●", rewriter.rewrite(Component.literal("😀" + supplementary + "\uE000")).getString());
        assertFalse(IconTextRewriter.isIcon(0xFFFFE));
        assertFalse(IconTextRewriter.isIcon(0x10FFFF));
        assertTrue(IconTextRewriter.isIcon(0x10FFFD));
    }

    @Test
    void repeatedRewritingDoesNotTouchTheCircle() {
        Component result = rewriter.rewrite(Component.literal("\uE001 test"));
        assertSame(result, rewriter.rewrite(result));
    }

    private static List<Run> runs(Component text) {
        List<Run> runs = new ArrayList<>();
        text.visit((style, value) -> {
            if (!value.isEmpty()) {
                runs.add(new Run(value, style));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return runs;
    }

    private record Run(String text, Style style) {
    }
}
