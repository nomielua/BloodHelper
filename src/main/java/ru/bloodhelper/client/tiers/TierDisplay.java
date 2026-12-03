package ru.bloodhelper.client.tiers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.StreamerMode;

public final class TierDisplay {
    private static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("bloodhelper","tiers"));
    private TierDisplay() {}
    public static Component decorate(String name, Component original, boolean tab) {
        var s = BloodHelperClient.config().otherTiers;
        if (original == null || !s.enabled || !(tab ? s.tab : s.nametags) || StreamerMode.hideNametags()) return original;
        var badge = TierService.badge(name, s.gamemode); if (badge == null) return original;
        var prefix = Component.empty();
        if (s.icons) {
            String icon = TierIcons.glyph(s.provider,badge.mode());
            if (!icon.isEmpty()) prefix.append(Component.literal(icon).withStyle(style -> style.withFont(FONT).withColor(0xFFFFFF))).append(" ");
        }
        int color = switch (badge.tier().charAt(2)) { case '1' -> 0xFFD55A; case '2' -> 0xD5DBE5; case '3' -> 0xDB9964; case '4' -> 0x8CDBA8; default -> 0x87B8E8; };
        prefix.append(Component.literal(badge.tier()).withStyle(style -> style.withColor(color)));
        return arrange(original, prefix, s.position);
    }
    static Component arrange(Component original, Component badge, String position) {
        var separator = Component.literal(" · ").withStyle(style -> style.withColor(0x888888));
        return "RIGHT".equals(position)
                ? Component.empty().append(original.copy()).append(separator).append(badge.copy())
                : Component.empty().append(badge.copy()).append(separator).append(original.copy());
    }
}
