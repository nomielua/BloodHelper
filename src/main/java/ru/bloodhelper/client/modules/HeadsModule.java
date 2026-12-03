package ru.bloodhelper.client.modules;

import java.util.Optional;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;
import ru.bloodhelper.client.BloodHelperClient;

/** Uses Minecraft's native skin glyph and tab head slot; no duplicate avatar renderer. */
public final class HeadsModule {
    private static final boolean EXTERNAL_CHAT_HEADS = FabricLoader.getInstance().isModLoaded("chat_heads")
            || FabricLoader.getInstance().isModLoaded("chatheads");
    private HeadsModule() {}
    public static boolean externalChatHeads() { return EXTERNAL_CHAT_HEADS; }
    public static boolean containsHead(Component message) {
        return message != null && message.visit((style,text) -> style.getFont() instanceof FontDescription.PlayerSprite
                ? Optional.of(Boolean.TRUE) : Optional.<Boolean>empty(), Style.EMPTY).orElse(false);
    }
    public static Component withoutOwnHead(Component original) {
        var parts = original.getSiblings();
        return parts.size() == 3 && "bloodhelper:heads".equals(parts.getFirst().getStyle().getInsertion()) ? parts.get(2) : original;
    }
    public static Component decorate(Component original) { return decorate(original, original); }
    public static Component decorate(Component original, Component identitySource) {
        Component previousHead = identitySource.getSiblings().size() == 3
                && "bloodhelper:heads".equals(identitySource.getSiblings().getFirst().getStyle().getInsertion())
                ? identitySource.getSiblings().getFirst() : null;
        original = withoutOwnHead(original);
        identitySource = withoutOwnHead(identitySource);
        var cfg = BloodHelperClient.config().heads;
        if (!cfg.enabled || !cfg.chat || EXTERNAL_CHAT_HEADS || StreamerMode.hideChat() || StreamerMode.hideNickname()
                || containsHead(original)) return original;
        if (previousHead != null) return Component.empty().append(previousHead).append(" ").append(original);
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return original;
        PlayerInfo[] sender = {null}; int[] offset = {0};
        identitySource.visit((style,text) -> {
            if (offset[0] > 160) return Optional.of(Boolean.TRUE);
            offset[0] += text.length();
            if (style.getHoverEvent() instanceof HoverEvent.ShowEntity entity
                    && entity.entity().type == net.minecraft.world.entity.EntityType.PLAYER)
                sender[0] = connection.getPlayerInfo(entity.entity().uuid);
            return sender[0] == null ? Optional.<Boolean>empty() : Optional.of(Boolean.TRUE);
        }, Style.EMPTY);
        if (sender[0] == null) {
            String prefix = identitySource.getString(160);
            for (var info : connection.getOnlinePlayers()) {
                String name = info.getProfile().name();
                if (prefix.matches("^\\s*(?:<|\\[)?" + Pattern.quote(name) + "(?:>|\\])?\\s*[:»>].*")
                        || prefix.startsWith("<"+name+"> ") || prefix.startsWith("["+name+"] ")) { sender[0] = info; break; }
            }
        }
        if (sender[0] == null) return original;
        Component head = Component.object(new PlayerSprite(ResolvableProfile.createResolved(sender[0].getProfile()), true)).withStyle(style -> style.withInsertion("bloodhelper:heads"));
        return Component.empty().append(head).append(" ").append(original);
    }
    public static boolean tabHeads(boolean alreadyVisible) {
        if (alreadyVisible) return true;
        var cfg = BloodHelperClient.config().heads;
        if (!cfg.enabled || !cfg.tab || StreamerMode.hideNickname() || StreamerMode.hideNametags()) return false;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        // A server or another mod can include native head glyphs in the tab name itself.
        for (var info : connection.getOnlinePlayers()) if (containsHead(info.getTabListDisplayName())) return false;
        return true;
    }
}
