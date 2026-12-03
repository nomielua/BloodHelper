package ru.bloodhelper.client.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Only replaces Minecraft's own surfaces. Resource-pack transparency is intentional artwork. */
public final class ReGlassResources {
    private static final Map<Identifier, Boolean> VANILLA = new HashMap<>();
    private static Object reloadToken;
    private static Set<Identifier> vanillaSprites;
    private record Prepared(Object token, Set<Identifier> sprites) {}
    private static volatile Prepared prepared;
    static void prepare(net.minecraft.server.packs.resources.ResourceManager manager, Object token) {
        prepared = new Prepared(token, ReGlassAtlasSources.vanillaSprites(manager));
    }
    private static Object checkedScreen;
    private static net.minecraft.network.chat.Component checkedTitle;
    private static boolean checkedCustom;
    private ReGlassResources() {}

    public static boolean vanillaTexture(Identifier texture) {
        if (texture == null || !"minecraft".equals(texture.getNamespace())) return false;
        refresh();
        return VANILLA.computeIfAbsent(texture, id -> Minecraft.getInstance().getResourceManager()
                .getResource(id).map(resource -> "vanilla".equals(resource.sourcePackId())).orElse(false));
    }

    public static boolean vanillaSprite(Identifier sprite) {
        if (sprite == null || !"minecraft".equals(sprite.getNamespace())) return false;
        refresh();
        if (vanillaSprites == null) vanillaSprites = ReGlassAtlasSources.vanillaSprites(Minecraft.getInstance().getResourceManager());
        return vanillaSprites.contains(sprite);
    }

    private static void refresh() {
        Object token = UiLanguage.cacheToken();
        if (reloadToken != token) { VANILLA.clear(); Prepared ready=prepared; vanillaSprites = ready != null && ready.token == token ? ready.sprites : null; checkedScreen = null; checkedTitle = null; reloadToken = token; }
    }

    /** Server menus often draw a whole GUI using a private-use glyph in their title. */
    public static boolean customContainer() {
        var screen = Minecraft.getInstance().gui.screen();
        if (!(screen instanceof AbstractContainerScreen<?>)) { checkedScreen = null; checkedTitle = null; return false; }
        var title = screen.getTitle();
        if (screen == checkedScreen && title.equals(checkedTitle)) return checkedCustom;
        boolean[] custom = {false};
        title.visit((style, text) -> {
            if (!style.getFont().equals(Style.EMPTY.getFont()) || ReGlassGuiRules.hasGuiGlyph(text)) custom[0] = true;
            return java.util.Optional.empty();
        }, Style.EMPTY);
        checkedScreen = screen;
        checkedTitle = title.copy();
        return checkedCustom = custom[0];
    }
}
