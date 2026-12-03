// Adapted from Bloodstone Circles 2.0.1, MIT. See bundled notice.
package ru.bloodhelper.client.circles;


import java.util.Optional;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringDecomposer;

public final class IconTextRewriter {
    private final ColorResolver colors;

    public IconTextRewriter(ColorResolver colors) {
        this.colors = colors;
    }

    public Component rewrite(Component input) {
        if (input == null || input.getString(2049).length()>2048 || input.visit(value -> {
            for (int offset = 0; offset < value.length();) {
                int codePoint = value.codePointAt(offset);
                if (isIcon(codePoint)) {
                    return Optional.of(Boolean.TRUE);
                }
                offset += Character.charCount(codePoint);
            }
            return Optional.empty();
        }).isEmpty()) {
            return input;
        }
        Result result = new Result();
        StringDecomposer.iterateFormatted(input, Style.EMPTY, (index, style, codePoint) -> {
            int color = isIcon(codePoint) ? colors.resolve(style, codePoint) : DominantColor.UNKNOWN;
            if (color != DominantColor.UNKNOWN) {
                result.append(0x25CF, Style.EMPTY.withColor(color)
                        .withClickEvent(style.getClickEvent())
                        .withHoverEvent(style.getHoverEvent())
                        .withInsertion(style.getInsertion()));
                result.changed = true;
            } else {
                result.append(codePoint, style);
            }
            return true;
        });
        return result.changed ? result.finish() : input;
    }

    public static boolean isIcon(int codePoint) {
        return codePoint >= 0xE000 && codePoint <= 0xF8FF
                || codePoint >= 0xF0000 && codePoint <= 0xFFFFD
                || codePoint >= 0x100000 && codePoint <= 0x10FFFD;
    }

    @FunctionalInterface
    public interface ColorResolver {
        int resolve(Style style, int codePoint);
    }

    private static final class Result {
        private final MutableComponent text = Component.empty();
        private final StringBuilder buffer = new StringBuilder();
        private Style style;
        private boolean changed;

        void append(int codePoint, Style nextStyle) {
            if (!nextStyle.equals(style)) {
                flush();
                style = nextStyle;
            }
            buffer.appendCodePoint(codePoint);
        }

        void flush() {
            if (!buffer.isEmpty()) {
                text.append(Component.literal(buffer.toString()).setStyle(style));
                buffer.setLength(0);
            }
        }

        Component finish() {
            flush();
            return text;
        }
    }
}
