package ru.bloodhelper.client.modules;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.NameVisibilitySettings;

/** Adaptation of Hoetty's Better Name Visibility; see docs/licenses/README_BetterNameVisibility.md. */
public final class BetterNameVisibilityModule {
    public static final int FULL_BRIGHT = 0x00F000F0;
    private BetterNameVisibilityModule() {}
    public static boolean active() { return BloodHelperClient.config().betterNameVisibilityEnabled(); }
    public static NameVisibilitySettings settings() { return BloodHelperClient.config().betterNameVisibility; }

    public static Matrix4f scalePose(Matrix4fc original, double exponent) {
        double distance = Math.sqrt((double)original.m30()*original.m30()
                + (double)original.m31()*original.m31() + (double)original.m32()*original.m32());
        float factor = NameVisibilitySettings.scale(distance, exponent);
        // A copied pose avoids accumulating transforms across repeated record accessors/passes.
        return new Matrix4f(original).translate(0, 9, 0).scale(factor).translate(0, -9, 0);
    }
    public static Component withoutTeamColors(Component original) {
        var copy = Component.empty();
        // Flatten inherited styles onto new fragments. Never modify a player's shared name component.
        original.visit((style, text) -> {
            copy.append(Component.literal(text).setStyle(style.withColor((TextColor)null)));
            return Optional.empty();
        }, Style.EMPTY);
        return copy;
    }
    public static FormattedCharSequence withoutTeamColors(FormattedCharSequence original) {
        return sink -> original.accept((index, style, point) -> sink.accept(index, style.withColor((TextColor)null), point));
    }
}
