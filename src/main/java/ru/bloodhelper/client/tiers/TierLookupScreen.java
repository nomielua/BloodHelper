package ru.bloodhelper.client.tiers;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.hud.HudMotion;
import ru.bloodhelper.client.modules.ModuleDetailScreen;
import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class TierLookupScreen extends ModuleDetailScreen {
    private static final List<String> PROVIDERS = List.of("CIS", "MC", "PVP", "A", "MY");
    private static final List<String> ORDER = List.of("vanilla","sword","axe","pot","nethpot","smp","uhc","mace","netherop","diaop","dsmp","suhc","creeper","cart","spearmace","smace","spear");
    private final String player;
    private final long opened = System.nanoTime();
    private final HudMotion.Value dropdown = new HudMotion.Value();
    private String provider = "CIS";
    private boolean expanded;
    private int menuX, menuY, menuWidth, menuHeight, menuScroll, maximumMenuScroll, headerY;

    public TierLookupScreen(String player) {
        super(null, tr("Тиры · ", "Tiers · ") + player);
        this.player = player;
        TierService.openLookup(this, provider, player);
    }
    @Override protected double appearance(long now) {
        return BloodHelperClient.config().animations ? 1 - Math.pow(1 - Math.clamp((now - opened) / 220_000_000d, 0, 1), 3) : 1;
    }
    @Override public void removed() { TierService.closeLookup(this); super.removed(); }
    @Override public void tick() {
        super.tick();
        if (BloodHelperClient.config().serverAllowsModule("otherTiers")) TierService.openLookup(this, provider, player);
        else TierService.closeLookup(this);
    }
    @Override protected int preferredPanelWidth() { return 590; }
    @Override protected int preferredPanelHeight() { return 420; }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame(g, tr("Тиры · ", "Tiers · ") + player, mx, my);
        boolean allowed = BloodHelperClient.config().serverAllowsModule("otherTiers");
        var view = TierService.lookupView(provider, player);
        headerY = bodyTop;
        menuX = left + 14; menuWidth = Math.max(1, Math.min(230, panelWidth - 28)); menuY = headerY + 25;
        button(g, menuX, headerY, menuWidth, providerName(provider) + (expanded ? "  ▴" : "  ▾"), mx, my, () -> expanded = !expanded);
        String status = !allowed ? tr("Просмотр отключён правилами мода", "Disabled by module policy")
                : !view.error().isEmpty() ? tr("Источник недоступен · ", "Source unavailable · ") + view.error()
                : !view.ready() ? tr("Загружаем тиры…", "Loading tiers…")
                : view.profile().ranks().isEmpty() ? tr("Для этого ника нет опубликованных тиров", "No published tiers for this name")
                : tr("Режимов с тиром: ", "Ranked modes: ") + view.profile().ranks().size();
        text(g, CustomFont.regular().ellipsize(status, 11, Math.max(1, panelWidth - 28)), left + 14, headerY + 31,
                !view.error().isEmpty() ? 0xFFE69B78 : MUTED);

        var modes = new LinkedHashSet<String>();
        for (String mode : ORDER) if (TierIcons.modes(provider).contains(mode)) modes.add(mode);
        view.profile().ranks().keySet().stream().sorted().forEach(modes::add);
        int columns = panelWidth >= 500 ? 3 : panelWidth >= 320 ? 2 : 1;
        int cellWidth = Math.max(1, (panelWidth - 36) / columns);
        int originalTop = bodyTop; bodyTop = headerY + 57;
        scrollbar(g, ((modes.size() + columns - 1) / columns) * 58);
        if (bodyBottom > bodyTop) {
            g.enableScissor(left + 8, bodyTop, left + panelWidth - 8, bodyBottom);
            int i = 0;
            for (String mode : modes) {
                int x = left + 14 + i % columns * cellWidth, y = bodyTop + i / columns * 58 - scroll;
                if (y + 52 >= bodyTop && y < bodyBottom)
                    kit(g, mode, allowed && view.ready() ? view.profile().ranks().get(mode) : null, x, y, cellWidth - 6);
                i++;
            }
            g.disableScissor();
        }
        bodyTop = originalTop;
        footer(g, tr("— нет опубликованного тира · данные выбранного сайта", "— no published tier · data from the selected website"));
        drawProviders(g, mx, my);
    }

    private void kit(GuiGraphicsExtractor g, String mode, String tier, int x, int y, int width) {
        UiDraw.rounded(g, x, y, width, 51, 8, ThemeColors.surface(0xB52B2D35));
        UiDraw.outline(g, x, y, width, 51, 8, ThemeColors.line());
        if (!TierIcons.glyph(provider, mode).isEmpty()) {
            String iconMode = provider.equals("MC") && mode.equals("nethpot") ? "netherop" : mode;
            Identifier texture = Identifier.fromNamespaceAndPath("bloodhelper", "textures/tiers/" + provider.toLowerCase(Locale.ROOT) + "-" + iconMode + ".png");
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x + 8, y + 10, 0, 0, 30, 30, 32, 32, 32, 32, 0xFFFFFFFF);
        }
        var font = CustomFont.medium();
        font.draw(g, font.ellipsize(modeName(mode), 10, Math.max(1, width - 48)), x + 44, y + 9, 10, TEXT);
        int color = tier == null ? MUTED : switch (tier.charAt(2)) {
            case '1' -> 0xFFFFD55A; case '2' -> 0xFFD5DBE5; case '3' -> 0xFFDB9964; case '4' -> 0xFF8CDBA8; default -> 0xFF87B8E8;
        };
        font.draw(g, tier == null ? "—" : tier, x + 44, y + 27, 13, color);
    }

    private void drawProviders(GuiGraphicsExtractor g, int mx, int my) {
        double amount = dropdown.to(expanded ? 1 : 0, System.nanoTime(), BloodHelperClient.config().animations, 190);
        int fullHeight = Math.min(120, Math.max(0, bodyBottom - menuY));
        maximumMenuScroll = Math.max(0, 120 - fullHeight);
        menuScroll = Math.clamp(menuScroll, 0, maximumMenuScroll);
        menuHeight = (int)Math.round(fullHeight * amount);
        if (menuHeight < 1) return;
        LiquidGlass.surfaceMenu(g, menuX, menuY, menuWidth, menuHeight, 8,
                ThemeColors.surface(0xFC21232B), BloodHelperClient.config());
        g.enableScissor(menuX, menuY, menuX + menuWidth, menuY + menuHeight);
        int row = 0;
        for (String source : PROVIDERS) {
            if (source.equals(provider)) continue;
            int y = menuY + 6 + row++ * 27 - menuScroll - (int)((fullHeight - menuHeight) * .12);
            if (y < menuY || y + 21 > menuY + menuHeight) continue;
            button(g, menuX + 5, y, menuWidth - 10, providerName(source), mx, my, () -> {
                provider = source; expanded = false; scroll = 0; menuScroll = 0;
                TierService.openLookup(this, source, player);
            });
        }
        g.disableScissor();
    }

    private boolean inMenu(double x, double y) { return x >= menuX && x < menuX + menuWidth && y >= menuY && y < menuY + menuHeight; }
    @Override protected boolean panelMouseClicked(MouseButtonEvent event, boolean doubled) {
        if (inMenu(event.x(), event.y())) { super.panelMouseClicked(event, doubled); return true; }
        boolean header = event.x() >= menuX && event.x() < menuX + menuWidth && event.y() >= headerY && event.y() < headerY + 21;
        if (expanded && !header) { expanded = false; return true; }
        return super.panelMouseClicked(event, doubled);
    }
    @Override protected boolean panelMouseScrolled(double x, double y, double horizontal, double vertical) {
        if (inMenu(x, y)) { menuScroll = Math.clamp(menuScroll - (int)Math.round(vertical * 27), 0, maximumMenuScroll); return true; }
        return super.panelMouseScrolled(x, y, horizontal, vertical);
    }
    private static String providerName(String source) {
        return switch (source) { case "MC" -> "MCTiers"; case "PVP" -> "PvPTiers"; case "A" -> "ATiers"; case "MY" -> "MyTiers"; default -> "CIS Tiers"; };
    }
    private static String modeName(String mode) {
        return switch (mode) {
            case "vanilla" -> "Crystal"; case "sword" -> "Sword"; case "axe" -> "Axe";
            case "pot" -> "Diamond Pot"; case "nethpot" -> "Netherite Pot"; case "netherop" -> "Nether OP";
            case "uhc" -> "UHC"; case "smp" -> "SMP"; case "mace" -> "Mace"; case "diaop" -> "Diamond OP";
            case "dsmp" -> "Diamond SMP"; case "suhc" -> "Shield UHC"; case "creeper" -> "Creeper";
            case "cart" -> "Minecart"; case "spearmace" -> "Spear Mace"; case "smace" -> "Shield Mace";
            case "spear" -> "Spear"; default -> mode;
        };
    }
}
