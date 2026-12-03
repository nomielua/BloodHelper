package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.hud.HudMotion;
import ru.bloodhelper.client.hud.NotificationWidget;
import ru.bloodhelper.client.hud.Notifications;
import ru.bloodhelper.client.hud.SessionTracker;
import ru.bloodhelper.client.modules.ChatTools;
import ru.bloodhelper.client.modules.DeathRecapModule;
import ru.bloodhelper.client.modules.LegendarySoundCatalog;
import ru.bloodhelper.client.modules.LegendarySoundVolume;
import ru.bloodhelper.client.modules.AbilityGuideModule;
import ru.bloodhelper.client.modules.QuickCommandsModule;
import ru.bloodhelper.client.modules.WaypointsModule;
import ru.bloodhelper.client.modules.StreamerMode;
import ru.bloodhelper.client.modules.ZoomModule;
import ru.bloodhelper.client.modules.DeathScreenshotModule;
import ru.bloodhelper.client.modules.CooldownReadyModule;
import ru.bloodhelper.client.modules.CombatHudModule;
import ru.bloodhelper.client.modules.DropGuardModule;
import ru.bloodhelper.client.resourcepack.BloodstoneResourcePack;
import ru.bloodhelper.client.discord.DiscordPresenceModule;
import ru.bloodhelper.client.discord.DiscordPresenceScreen;

import java.io.IOException;
import java.util.*;
import java.util.function.*;

import static ru.bloodhelper.client.gui.UiDraw.*;

/** Expensive 4.0's 400x250 composition, ported at 2x logical resolution to 1.21.11.
 * Source: dest4590/Expensive_4.0, 3cf31b7; see docs/EXPENSIVE_GUI_RU.md.
 * Only visual composition/assets are used. All settings bind our own client config.
 */
public final class BloodHelperScreen extends Screen implements BackgroundMenuScreen {
    public static final int MENU_WIDTH = 800, MENU_HEIGHT = 500;
    private static final int W = MENU_WIDTH, H = MENU_HEIGHT;
    private static final int CONTENT_X = 190, CONTENT_TOP = 78, CONTENT_BOTTOM = 478, COLUMN_W = 274;
    private static final int TEXT = 0xFFE0E1E4, MUTED = 0xFF989BA2, FAINT = 0xFF72767E;
    private static final int PANEL = 0xFF191A1D, LINE = 0xFF292B30;
    private static final int LANGUAGE_X = 514, LANGUAGE_Y = 13, LANGUAGE_W = 74, LANGUAGE_H = 30;
    private static final int CARD_BASE_HEIGHT = 59;
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("bloodhelper", "textures/logo.png");
    private enum Page { VISUALS, APPEARANCE, PROFILES, ABOUT }
    private enum Module {
        HOTBAR_MARKERS("hotbarMarkers"), HOTBAR_KEYS("hotbarKeys"), TOTEM_ANIMATION("totemAnimation"), SCOREBOARD_CONTROL("scoreboardControl"), HEALTH_DISPLAY("healthDisplay"), TITLES_CONTROL("titlesControl"), ACTIONBAR_CONTROL("actionbarControl"), CHAT_CALCULATOR("chatCalculator"),
        TIME_CHANGER("timeChanger"), WEATHER_CHANGER("weatherChanger"), FULL_BRIGHT("fullBright"), AMBIENCE("ambience"), COMMAND_LAYOUT("commandLayout"),
        CROSSHAIR("crosshair"), GENERAL_HUD("generalHud"), REACH_DISPLAY("reachDisplay"), COMBO_COUNTER("comboCounter"), SATURATION("saturation"), HITBOXES("hitboxes"), FREE_LOOK("freeLook"), OTHER_TIERS("otherTiers"),
        AI_ASSISTANT("aiAssistant"), ASPECT_RATIO("aspectRatio"), MOTION_BLUR("motionBlur"), BETTER_NAME_VISIBILITY("betterNameVisibility"), OPTIMIZER("optimizer"), LEGENDARY_VISUALS("legendaryVisuals"), SIZE_TIMER("sizeTimer"), SKINS("skins"), INVENTORY_PROFILES("inventoryProfiles"), INVENTORY_SEARCH("inventorySearch"), SCREENSHOT_ACTIONS("screenshotActions"),
        COMBAT_HUD("combatHud"), COOLDOWNS("cooldowns"), MUSIC("music"), ARMOR("armor"),
        ITEM_COUNTER("itemCounter"), NOTIFICATIONS("notifications"), PERFORMANCE("performance"), SESSION("session"), CPS("cps"),
        DEATH_RECAP("deathRecap"), CHAT_TOOLS("chatTools"), EFFECTS("effects"), OPPONENT_COOLDOWNS("opponentCooldowns"),
        LEGENDARY_SIZE("legendarySize"), LEGENDARY_SOUNDS("legendarySounds"), BLOODSTONE_PACK("resourcePack"),
        ABILITY_GUIDE("abilityGuide"), QUICK_COMMANDS("quickCommands"), WAYPOINTS("waypoints"), STREAMER("streamer"), ZOOM("zoom"), DEATH_SCREENSHOT("deathScreenshot"), CHAT_MENTIONS("chatMentions"), COOLDOWN_READY("cooldownReady"), MUSIC_DUCKING("musicDucking"), DROP_GUARD("dropGuard"), SLOT_LOCKS("slotLocks"),
        SHULKER_PREVIEW("shulkerPreview"), CHAT_DRAFTS("chatDrafts"), COORDINATE_LINKS("coordinateLinks"), BACKGROUND_ALERTS("backgroundAlerts"), DISCORD_PRESENCE("discordPresence"), WATERMARK("watermark"), LOGIN_GUARD("loginGuard"), HEADS("heads"), BLOODSTONE_CIRCLES("bloodstoneCircles");
        final String id;
        Module(String id) { this.id = id; }
    }
    private static final int MAX_SELECTED_ITEMS = 8;
    private static final List<ItemPreset> ITEM_PRESETS = List.of(
            new ItemPreset("totem", "minecraft:totem_of_undying", "Totem", "Тотем бессмертия"),
            new ItemPreset("pearl", "minecraft:ender_pearl", "Ender pearl", "Жемчуг Эндера"),
            new ItemPreset("gapple", "minecraft:golden_apple", "Golden apple", "Золотое яблоко"),
            new ItemPreset("enchantedGapple", "minecraft:enchanted_golden_apple", "Ench. golden apple", "Зачарованное золотое яблоко"),
            new ItemPreset("arrow", "minecraft:arrow", "Arrow", "Обычная стрела"),
            new ItemPreset("spectralArrow", "minecraft:spectral_arrow", "Spectral arrow", "Спектральная стрела"),
            new ItemPreset("expBottle", "minecraft:experience_bottle", "Experience bottle", "Пузырёк опыта"),
            new ItemPreset("windCharge", "minecraft:wind_charge", "Wind charge", "Заряд ветра"));
    private final Screen parent;
    private boolean indexingSettings;
    private Module indexingModule;
    private final List<SettingHit> settingIndex = new ArrayList<>();
    private String indexedLanguage = "";
    private Page indexedPage;
    private String lastSettingQuery = "";
    private List<SettingHit> matchedSettings = List.of();
    private record SettingHit(Module module, String name, String description, Row row) {}
    private Row searchable(int height, String id, String name, String desc, RowDraw draw) {
        Row row = new Row(height, draw);
        if(indexingSettings) settingIndex.add(new SettingHit(indexingModule, name, desc, row));
        return row;
    }
    private List<SettingHit> findSettings(String query) {
        if(query.isBlank())return List.of();
        if(!indexedLanguage.equals(cfg().language)) {
            settingIndex.clear(); indexingSettings=true;
            try {
                for(Module module:Module.values()){if (nestedModule(module) || isStaff(module) || !ru.bloodhelper.client.policy.RemoteModulePolicy.availableOffline(module.id)) continue; indexingModule=module;rows(module);}
                indexingModule=null;appearance(null);
            } finally { indexingSettings=false; indexingModule=null; }
            indexedLanguage=cfg().language;lastSettingQuery="";
        }
        if(!query.equals(lastSettingQuery) || indexedPage != page) {
            indexedPage = page;
            matchedSettings=settingIndex.stream().filter(hit -> !isStaff(hit.module)).filter(hit -> ru.bloodhelper.client.modules.ItemSearchQuery.matches(
                    hit.name+" "+hit.description,query)).limit(60).toList();
            lastSettingQuery=query;
        }
        return matchedSettings;
    }
    private final AiAssistantPanel assistant = new AiAssistantPanel(this::openAssistantTarget, this::assistantCatalog, this::executeAssistantAction);
    private final MenuAvatar avatar = new MenuAvatar();
    private final List<Hit> hits = new ArrayList<>();
    private final List<FieldHit> fields = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private final EnumSet<Module> expanded = EnumSet.noneOf(Module.class);
    private final Set<String> advanced = new HashSet<>();
    private final HudMotion motion = new HudMotion();
    private final HudMotion layoutMotion = new HudMotion();
    private final HudMotion.Value dropdownMotion = new HudMotion.Value();
    private final HudMotion.Value pageMotion = new HudMotion.Value();
    private final HudMotion.Value languageHintMotion = new HudMotion.Value();
    private final HudMotion.Value languageHintPosition = new HudMotion.Value();
    private double languageHintX = LANGUAGE_X + 18 - 78;
    private final Map<Module, List<Row>> retainedCards = new EnumMap<>(Module.class);
    private final Map<String, List<Row>> retainedSections = new HashMap<>();
    private long frameNanos;
    private final long openedAt = System.nanoTime();
    private Page page = Page.VISUALS;
    private GuiTextField search, profileName, pvpGroup, watermarkText, violationPhrases, focused;
    private double menuScale = 1, originX, originY, mouseX, mouseY, scroll, maxScroll, profileScroll;
    private Slider dragging;
    private Dropdown dropdown, closingDropdown;
    private double dropdownScroll;
    private ThemeColorPicker colorPicker;
    private ClipArea detailClip;
    private boolean rowsInteractive = true;
    private String pressedControl = "";
    private boolean contentClip, capturingKey;
    private InputConstants.Key capturedMenuPress;
    private String notice = "", deleteCandidate = "";
    private String legendarySoundQuery;
    private long noticeUntil, deleteUntil, notificationPreviewUntil;
    private List<String> profiles = List.of();

    public BloodHelperScreen() { this(null); }
    private final String restoredQuery;
    public BloodHelperScreen(Screen parent) {
        super(Component.literal("BLOODHELPER")); this.parent = parent;
        var state = ru.bloodhelper.client.config.ConfigStore.menuState();
        page = Page.valueOf(state.page); restoredQuery = state.query;
        for (Module module : Module.values()) if (state.expanded.contains(module.id)) expanded.add(module);
        advanced.addAll(state.advanced); scroll = state.scroll; profileScroll = state.profileScroll;
        legendarySoundQuery = restoredQuery.strip().toLowerCase(Locale.ROOT);
    }
    private void rememberNavigation() {
        if (search == null) return;
        var state = new ru.bloodhelper.client.config.MenuState();
        state.page = page.name(); state.query = search.getValue(); state.scroll = scroll; state.profileScroll = profileScroll;
        state.expanded = expanded.stream().map(module -> module.id).toList();
        state.advanced = advanced.stream().sorted().toList();
        ru.bloodhelper.client.config.ConfigStore.rememberMenuState(state);
    }
    private ClientConfig cfg() { return ru.bloodhelper.client.config.ConfigStore.get(); }
    private boolean assistantEnabled() { return cfg().aiAssistant.enabled && cfg().serverAllowsModule("aiAssistant"); }
    private boolean ru() { return !"en".equals(cfg().language); }
    private String tr(String russian, String english) { return ru() ? russian : english; }
    private int accent() { return alpha(cfg().accent, 255); }
    private int softAccent() { return blend(cfg().accent, 0xFFFFFF, .32); }
    private double animate(String key, double target) {
        return motion.value(key, target, frameNanos, cfg().animations, RenderQuality.animationMillis(140));
    }
    private double animateLayout(String key, double target) {
        return layoutMotion.value(key, target, frameNanos, cfg().animations && !(contentBar.active() && key.endsWith(".scroll")), RenderQuality.animationMillis(150));
    }
    private boolean hovered(int x, int y, int w, int h) {
        return rowsInteractive && contains(x, y, w, h) && currentClip().contains(mouseX, mouseY);
    }
    private void resetContentMotion() {
        layoutMotion.reset(); retainedCards.clear(); retainedSections.clear();
    }
    private void press(String id) {
        pressedControl = id;
        motion.value(id + ".press", 1, System.nanoTime(), false, 0);
    }
    private double pressed(String id) { return animate(id + ".press", pressedControl.equals(id) ? 1 : 0); }
    private float lift(double hover) {
        // Only the foreground moves: layout, clipping and pointer targets remain fixed.
        return cfg().animations ? (float)(1.5 * hover) : 0;
    }
    private void liftedIcon(GuiGraphicsExtractor g, String icon, int x, int y, int size, int color, double hover) {
        g.pose().pushMatrix();
        g.pose().translate(0, -lift(hover));
        UiIcons.draw(g, icon, x, y, size, color);
        g.pose().popMatrix();
    }

    @Override protected void init() {
        motion.reset(); resetContentMotion(); dragging = null; detailClip = null;
        dropdown = null; closingDropdown = null; dropdownMotion.reset(); colorPicker = null;
        languageHintMotion.to(0, System.nanoTime(), false, 0);
        String query = search == null ? restoredQuery : search.getValue();
        String name = profileName == null ? "" : profileName.getValue();
        search = new GuiTextField(612, 20, 128, 18, tr("Поиск настроек", "Search settings")); search.setMaxLength(80); search.setTextSize(13);
        search.setValue(query);
        search.setResponder(value -> {
            scroll = 0; closeDropdown(); resetContentMotion();
            if (page != Page.VISUALS) { page = Page.VISUALS; profileScroll = 0; pageMotion.to(0, System.nanoTime(), false, 0); }
        });
        profileName = new GuiTextField(209, 135, 300, 20, tr("Название профиля", "Profile name"));
        profileName.setMaxLength(40); profileName.setValue(name);
        profileName.setFilter(value -> value.matches("[\\p{L}\\p{N} _-]*"));
        pvpGroup = new GuiTextField(0, 0, COLUMN_W - 36, 20, "minecraft:trident");
        pvpGroup.setMaxLength(128); pvpGroup.setTextSize(13); pvpGroup.setValue(cfg().pvp.cooldownGroup);
        pvpGroup.setResponder(value -> { if (Identifier.tryParse(value) != null) cfg().pvp.cooldownGroup = value; });
        watermarkText = new GuiTextField(0, 0, COLUMN_W - 36, 20, "BloodHelper");
        watermarkText.setMaxLength(96); watermarkText.setTextSize(13); watermarkText.setValue(cfg().watermark.text);
        watermarkText.setResponder(value -> cfg().watermark.text = ru.bloodhelper.client.config.WatermarkSettings.cleanText(value));
        violationPhrases = new GuiTextField(0, 0, COLUMN_W - 36, 20, tr("слово, фраза", "word, phrase"));
        violationPhrases.setMaxLength(4096); violationPhrases.setTextSize(13); violationPhrases.setValue(cfg().chatViolations.phrases);
        violationPhrases.setResponder(value -> cfg().chatViolations.phrases = value);
        focus(null); if (page == Page.PROFILES) refreshProfiles(); updateTransform();
    }

    public static double fittedScale(int width, int height, double preferred) {
        double fit = Math.min((width - 12.) / W, (height - 12.) / H);
        return Math.max(.1, Math.min(fit, fit * .96 * .70 * preferred));
    }
    private boolean releaseNoticeVisible() {
        return ru.bloodhelper.client.policy.ClientControlPolicy.global().announcement().visibleFor(BloodHelperClient.VERSION);
    }
    private int totalHeight() { return H + (releaseNoticeVisible() ? 84 : 0) + (ru.bloodhelper.client.community.CommunityPanels.menuVisible()?79:0); }
    private void updateTransform() {
        updateTransform(width, height);
    }
    private void updateTransform(int width, int height) {
        if (dragging != null) return;
        int totalWidth = assistantEnabled() ? W + AiAssistantPanel.GAP + AiAssistantPanel.WIDTH : W;
        double fit = Math.max(.1, Math.min((width - 12.) / totalWidth, (height - 12.) / totalHeight()));
        double target = Math.min(fittedScale(width, height, cfg().guiScale), fit);
        menuScale = motion.value("menu.scale", target, System.nanoTime(), cfg().animations, RenderQuality.animationMillis(150));
        menuScale = Math.min(menuScale, fit);
        originX = (width - totalWidth * menuScale) / 2;
        originY = (height - totalHeight() * menuScale) / 2 + (ru.bloodhelper.client.community.CommunityPanels.menuVisible()?79*menuScale:0);
        if (cfg().animations) {
            double t = Math.clamp((System.nanoTime() - openedAt) / (RenderQuality.animationMillis(180) * 1_000_000.), 0, 1);
            originY += 10 * Math.pow(1 - t, 3) * menuScale;
        }
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // The native blur barrier includes the live HUD and leaves menu text sharp.
        if (minecraft.level == null) extractPanorama(g, delta);
        MenuBackdrop.render(g);
        minecraft.gui.hud.extractDeferredSubtitles();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long measured = RenderMetrics.begin();
        try { renderMenu(g,mx,my,delta); }
        finally { RenderMetrics.endMenu(measured); }
    }
    private void renderMenu(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frameNanos = System.nanoTime();
        // Window/scaled-screen/render snapshots can briefly disagree during a resize.
        // RenderPearl rejects empty scissors; keep this frame inside every current viewport.
        var window = minecraft.getWindow();
        var viewport = minecraft.gameRenderer.gameRenderState().windowRenderState;
        int safeScale = Math.max(1, Math.max(window.getGuiScale(), viewport.guiScale));
        int safeWidth = Math.min(window.getWidth(), viewport.width > 0 ? viewport.width : window.getWidth());
        int safeHeight = Math.min(window.getHeight(), viewport.height > 0 ? viewport.height : window.getHeight());
        updateTransform(Math.min(g.guiWidth(), safeWidth / safeScale), Math.min(g.guiHeight(), safeHeight / safeScale));
        mouseX = (mx - originX) / menuScale; mouseY = (my - originY) / menuScale;
        contentBar.hide(); dropdownBar.hide(); hits.clear(); fields.clear(); sliders.clear(); contentClip = false; detailClip = null; rowsInteractive = true;
        g.fill(0, 0, width, height, 0x98000000);
        g.pose().pushMatrix();
        g.pose().translate((float)originX, (float)originY); g.pose().scale((float)menuScale, (float)menuScale);
        menuSurface(g);
        refreshFieldHints();
        sidebar(g); header(g);
        switch (page) {
            case VISUALS -> modules(g);
            case APPEARANCE -> appearance(g);
            case PROFILES -> profiles(g);
            case ABOUT -> about(g);
        }
        double entered = pageMotion.to(1, frameNanos, cfg().animations, RenderQuality.animationMillis(130));
        if (entered < .999) rounded(g, 185, CONTENT_TOP - 5, 582, CONTENT_BOTTOM - CONTENT_TOP + 5, 5,
                alpha(0x111215, (int)(48 * (1 - entered))));
        if (focused != null && fields.stream().noneMatch(f -> f.box == focused)) focus(null);
        if (System.currentTimeMillis() >= noticeUntil) {
            String policyStatus = ru.bloodhelper.client.policy.RemoteModulePolicy.status(ru());
            label(g, fit(policyStatus, 10, 548), 200, 483, 10, MUTED);
        }
        if (System.currentTimeMillis() < noticeUntil) {
            rounded(g, 190, 481, 568, 17, 3, ThemeColors.surface(0xFF191A1E));
            label(g, fit(notice, 11, 548), 200, 483, 11, MUTED);
        }
        if (dropdown != null) {
            String anchorId = dropdown.id;
            if (hits.stream().noneMatch(hit -> hit.id.equals(anchorId))) closeDropdown();
        }
        if (assistantEnabled()) assistant.render(g, W + AiAssistantPanel.GAP, cfg(), mouseX, mouseY);
        else assistant.close();
        releaseNotice(g);
        ru.bloodhelper.client.community.CommunityPanels.menu(g,W);
        drawDropdown(g);
        if (colorPicker != null) { g.nextStratum(); colorPicker.render(g, mouseX, mouseY); }
        g.pose().popMatrix();
        if (colorPicker == null && notificationPreviewUntil != 0 && System.nanoTime() < notificationPreviewUntil) NotificationWidget.render(g, cfg(), true);
        // The tooltip advances every frame, including after the pointer has left.
        g.pose().pushMatrix();
        g.pose().translate((float)originX, (float)originY);
        g.pose().scale((float)menuScale, (float)menuScale);
        languageTooltip(g);
        g.pose().popMatrix();
    }

    private void menuSurface(GuiGraphicsExtractor g) {
        boolean glass = "LIQUID_GLASS".equals(cfg().surfaceStyle);
        if (glass) {
            // Read the world once for the outer sheet. Nested panels below are
            // composited tints, so they cannot cut through this darker material.
            LiquidGlass.surfaceMenu(g, 0, 0, W, H, 15, ThemeColors.surface(0xF214151A), cfg());
            if (ReGlassCompat.installed()) UiDraw.roundedSolid(g,0,0,W,H,15,ThemeColors.surface(0x8020242B));
            g.enableScissor(1, 1, 176, H - 1);
            UiDraw.roundedSolid(g, 1, 1, W - 2, H - 2, 14, ThemeColors.surface(0x80101217));
            g.disableScissor();
            g.fill(176, 1, 177, H - 1, alpha(ThemeColors.line(), 150));
        } else if ("OUTLINE".equals(cfg().surfaceStyle)) {
            OutlineSurface.draw(g, 0, 0, W, H, 8, 255, cfg(), true);
            // A neutral sidebar stays distinct without a second world snapshot.
            rounded(g, 1, 1, 175, H - 2, 7, alpha(ThemeColors.surface(0xFF101114), 88));
            g.fill(176, 1, 177, H - 1, alpha(ThemeColors.icon(cfg().accent), 110));
        } else {
            border(g, 0, 0, W, H, 6, ThemeColors.surface(0xFF141518), ThemeColors.surface(0xFF36373B));
            rounded(g, 1, 1, 175, H - 2, 5, ThemeColors.surface(0xFF101114));
            g.fill(169, 1, 176, H - 1, ThemeColors.surface(0xFF101114));
            g.fill(176, 1, 177, H - 1, ThemeColors.line());
        }
        g.fill(190, 60, 773, 61, alpha(ThemeColors.line(), glass ? 112 : 255));
        g.fill(18, 433, 152, 434, alpha(ThemeColors.line(), glass ? 128 : 255));
    }
    private void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius) {
        if ("LIQUID_GLASS".equals(cfg().surfaceStyle)) {
            int corner = Math.max(8, Math.min(12, radius));
            if (RenderQuality.shadows()) rounded(g, x, y + 2, w, h, corner, 0x22000000);
            rounded(g, x, y, w, h, corner, ThemeColors.surface(0xD51D2027));
            outline(g, x, y, w, h, corner, ThemeColors.surface(0x54474C58));
        } else if ("OUTLINE".equals(cfg().surfaceStyle)) {
            OutlineSurface.draw(g, x, y, w, h, Math.clamp(radius, 4, 8), 220, cfg(), true);
        } else {
            int corner = Math.min(4, radius);
            rounded(g,x,y,w,h,corner,ThemeColors.surface(PANEL));
            outline(g,x,y,w,h,corner,ThemeColors.line());
        }
    }
    private static void texture(GuiGraphicsExtractor g, String name, int x, int y, int w, int h, int sw, int sh, int color) {
        Identifier id = Identifier.fromNamespaceAndPath("bloodhelper", "textures/expensive/" + name + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, sw, sh, sw, sh, color);
    }
    private void logo(GuiGraphicsExtractor g, int x, int y, int w) {
        BrandLogo.draw(g, x, y, w);
    }
    private static void label(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        CustomFont.regular().draw(g, s, x, y, size, color);
    }
    private static void strong(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        CustomFont.medium().draw(g, s, x, y, size, color);
    }
    private static String fit(String s, float size, float width) { return CustomFont.regular().ellipsize(s, size, width); }
    private void sidebar(GuiGraphicsExtractor g) {
        logo(g, 26, 13, 118);
        int selectedY = (int)Math.round(animate("nav.selection", 100 + page.ordinal() * 38));
        rounded(g, 12, selectedY, 146, 34, 4, ThemeColors.selectedSurface());
        rounded(g, 12, selectedY + 7, 2, 20, 1, accent());
        nav(g, Page.VISUALS, tr("Модули", "Modules"), "modules", 100);

        nav(g, Page.APPEARANCE, tr("Оформление", "Appearance"), "palette", 138);
        nav(g, Page.PROFILES, tr("Конфиги", "Configs"), "profiles", 176);
        nav(g, Page.ABOUT, tr("О клиенте", "About"), "about", 214);
        button(g, "nav.binds", 18, 338, 134, 30, tr("Бинды", "Bind Manager"), () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.BindManagerScreen(this)));
        button(g, "nav.hud", 18, 378, 134, 30, tr("Редактор HUD", "HUD Editor"), () -> BloodHelperClient.openHudEditor(this));
        avatar.render(g, minecraft, 18, 452, 28);
        var profile = minecraft.player == null ? minecraft.getGameProfile() : minecraft.player.getGameProfile();
        String playerName = profile.name();
        boolean hideIdentity = StreamerMode.hideNickname();
        int nicknameColor = ru.bloodhelper.client.policy.ClientControlPolicy.enabled()
                ? ru.bloodhelper.client.cosmetic.CosmeticNames.displayColor(profile.id(), playerName, TEXT, hideIdentity) : TEXT;
        String shownNickname=fit(StreamerMode.displayName(playerName),13,102);
        var nicknamePalette=ru.bloodhelper.client.policy.ClientControlPolicy.enabled()?ru.bloodhelper.client.cosmetic.CosmeticNames.palette(profile.id(),playerName,hideIdentity):java.util.Optional.<ru.bloodhelper.client.cosmetic.NicknamePalette>empty();
        if(nicknamePalette.isPresent()&&nicknamePalette.get().colors().size()>1){
            long time=System.nanoTime()/1_000_000L;
            for(int i=0;i<shownNickname.length();i++)strong(g,shownNickname.substring(i,i+1),54+CustomFont.medium().width(shownNickname.substring(0,i),13),453,13,0xFF000000|nicknamePalette.get().at(i,playerName.length(),time));
        }else strong(g,shownNickname,54,453,13,nicknameColor);
        label(g, ru.bloodhelper.client.cosmetic.CosmeticNames.uidLabel(hideIdentity), 54, 470, 10, FAINT);
    }
    private void nav(GuiGraphicsExtractor g, Page target, String title, String icon, int y) {
        boolean active = page == target;
        double selection = animate("nav.active." + target, active ? 1 : 0);
        double hover = animate("nav.hover." + target, contains(12, y, 146, 34) ? 1 : 0);
        if (hover > .01) rounded(g, 12, y, 146, 34, 4, alpha(0x24252B, (int)(90 * hover * (1 - selection))));
        liftedIcon(g, icon, 26, y + 8, 18, blend(MUTED, softAccent(), selection), hover);
        strong(g, title, 56, y + 9 - lift(hover), 14, blend(MUTED, TEXT, selection));
        hit("nav." + target.name().toLowerCase(Locale.ROOT), 12, y, 146, 34, () -> {
            if (target == Page.PROFILES) { minecraft.gui.setScreen(new ru.bloodhelper.client.modules.ConfigProfilesScreen(this)); return; }
            if (page == target) return;
            page = target; scroll = 0; profileScroll = 0; closeDropdown(); focus(null); resetContentMotion();
            pageMotion.to(0, System.nanoTime(), false, 0);
            if (page == Page.PROFILES) refreshProfiles();
        });
    }
    private static boolean isStaff(Module m) { return m != null && ModuleCategory.forModule(m.id) == ModuleCategory.STAFF; }
    private void header(GuiGraphicsExtractor g) {
        String title = switch (page) { case VISUALS -> tr("Модули", "Modules"); case APPEARANCE -> tr("Оформление", "Appearance"); case PROFILES -> tr("Конфиги", "Configs"); case ABOUT -> tr("О клиенте", "About"); };
        strong(g, title, 190, 21, 16, TEXT);
        double paletteHover = animate("theme.palette.hover", hovered(470, 13, 32, 30) ? 1 : 0);
        border(g, 470, 13, 32, 30, 4, ThemeColors.surface(0xFF24262D), ThemeColors.icon(alpha(accent(), 120)));
        liftedIcon(g, "palette", 478, 20, 17, TEXT, paletteHover);
        hit("theme.palette", 470, 13, 32, 30, this::openThemePicker);
        languageButton(g);
        border(g, 600, 13, 160, 30, 4, ThemeColors.surface(0xFF101114), blend(ThemeColors.line(), ThemeColors.icon(0xFF746574), animate("search.focus", focused == search ? 1 : 0)));
        field(g, search, 612, 19, 122, "search");
        UiIcons.draw(g, "search", 739, 21, 15, MUTED);
        double closeHover = animate("close.hover", hovered(770, 12, 26, 32) ? 1 : 0);
        liftedIcon(g, "close", 775, 22, 12, blend(MUTED, TEXT, closeHover), closeHover);
        hit("close", 770, 12, 26, 32, this::onClose);
    }
    private void languageButton(GuiGraphicsExtractor g) {
        border(g, LANGUAGE_X, LANGUAGE_Y, LANGUAGE_W, LANGUAGE_H, 4, ThemeColors.surface(0xFF111215), ThemeColors.line());
        // The compatibility target is added first: direct segments always receive clicks first.
        hit("language", LANGUAGE_X, LANGUAGE_Y, LANGUAGE_W, LANGUAGE_H,
                () -> setLanguage(ru() ? "en" : "ru"));
        languageSegment(g, "ru", "RU", LANGUAGE_X, ru());
        languageSegment(g, "en", "EN", LANGUAGE_X + 37, !ru());
        g.fill(LANGUAGE_X + 37, LANGUAGE_Y + 6, LANGUAGE_X + 38, LANGUAGE_Y + 24, ThemeColors.line());
    }
    private void languageSegment(GuiGraphicsExtractor g, String language, String caption, int x, boolean selected) {
        double active = animate("language.active." + language, selected ? 1 : 0);
        double hover = animate("language.hover." + language, contains(x, LANGUAGE_Y, 37, LANGUAGE_H) ? 1 : 0);
        if (hover > .01) rounded(g, x + 2, LANGUAGE_Y + 2, 33, 26, 3, alpha(ThemeColors.selectedSurface(), (int)(180 * hover * (1 - active))));
        if (active > .01) {
            rounded(g, x + 2, LANGUAGE_Y + 2, 33, 26, 3, alpha(blend(cfg().accent, ThemeColors.light() ? 0xFFFFFF : 0x141518, ThemeColors.light() ? .86 : .74), (int)(255 * active)));
            g.fill(x + 9, LANGUAGE_Y + 27, x + 28, LANGUAGE_Y + 28, alpha(accent(), (int)(255 * active)));
        }
        strong(g, caption, x + (37 - CustomFont.medium().width(caption, 12)) / 2,
                LANGUAGE_Y + 8 - lift(hover), 12, blend(MUTED, TEXT, Math.max(active, hover)));
        hit("language." + language, x, LANGUAGE_Y, 37, LANGUAGE_H, () -> setLanguage(language));
    }
    private void languageTooltip(GuiGraphicsExtractor g) {
        boolean hovering = colorPicker == null && contains(LANGUAGE_X, LANGUAGE_Y, LANGUAGE_W, LANGUAGE_H);
        if (hovering) languageHintX = LANGUAGE_X + (mouseX < LANGUAGE_X + 37 ? 18 : 55) - 78;
        double visibility = languageHintMotion.to(hovering ? 1 : 0, frameNanos, cfg().animations, RenderQuality.animationMillis(160));
        double followed = languageHintPosition.to(languageHintX, frameNanos, cfg().animations, RenderQuality.animationMillis(170));
        if (visibility < .002 || colorPicker != null) return;
        int x = (int)Math.round(followed), y = 51 + (int)Math.round(3 * (1 - visibility)), w = 156;
        int opacity = (int)Math.round(255 * visibility);
        int fill = alpha(ThemeColors.surface(0xFF383B44), opacity);
        if ("LIQUID_GLASS".equals(cfg().surfaceStyle)) {
            rounded(g,x,y+2,w,47,7,alpha(0,opacity/6));
            LiquidGlass.surfaceMenu(g,x,y,w,47,7,fill,cfg());
        } else if ("OUTLINE".equals(cfg().surfaceStyle)) {
            OutlineSurface.draw(g,x,y,w,47,5,opacity,cfg(),true);
        } else border(g,x,y,w,47,4,fill,alpha(ThemeColors.surface(0xFF9194A0),opacity));
        strong(g, "Смена языка.", x + 12, y + 8, 12, alpha(TEXT,opacity));
        label(g, "Language changer.", x + 12, y + 26, 12, alpha(MUTED,opacity));
    }
    private void setLanguage(String language) {
        cfg().language = "en".equals(language) ? "en" : "ru";
        resetContentMotion();
        closeDropdown();
        notice = "";
        noticeUntil = 0;
        refreshFieldHints();
        save();
    }
    private void refreshFieldHints() {
        if (search != null) search.setHint(tr("Поиск настроек", "Search settings"));
        if (profileName != null) profileName.setHint(tr("Название профиля", "Profile name"));
    }
    private String moduleName(Module m) { return switch (m) {
        case BLOODSTONE_CIRCLES -> "BloodStone Circles";
        case LOGIN_GUARD -> "Login Guard";
        case HEADS -> "Heads";
        
        
        
        
        case HOTBAR_MARKERS -> tr("Метки хотбара", "Hotbar markers");
        case HOTBAR_KEYS -> tr("Клавиши хотбара", "Hotbar keys");
        case TOTEM_ANIMATION -> tr("Анимация тотема", "Totem animation");
        case SCOREBOARD_CONTROL -> tr("Серверное табло", "Scoreboard");
        case HEALTH_DISPLAY -> tr("Отображение здоровья", "Health display");
        case TITLES_CONTROL -> tr("Серверные заголовки", "Server titles");
        case ACTIONBAR_CONTROL -> tr("Строка действий", "Actionbar");
        case CHAT_CALCULATOR -> tr("Калькулятор в чате", "Chat calculator");
        case TIME_CHANGER -> tr("Время суток", "Time Changer");
        case WEATHER_CHANGER -> tr("Погода", "Weather Changer");
        case FULL_BRIGHT -> tr("FullBright", "FullBright");
        case AMBIENCE -> tr("Ambience", "Ambience");
        
        
        
        
        
        
        
        
        
        
        case COMMAND_LAYOUT -> tr("Команды в любой раскладке", "Command layout fix");

        case GENERAL_HUD -> tr("Элементы HUD", "HUD elements");
        case REACH_DISPLAY -> ru.bloodhelper.client.compat.ExternalHudMods.reachName();
        case COMBO_COUNTER -> tr("Счётчик комбо", "Combo counter");
        case SATURATION -> tr("Насыщение · AppleSkin", "Saturation · AppleSkin");
        case CROSSHAIR -> "Crosshair";
        case HITBOXES -> tr("Визуальные хитбоксы", "Visual hitboxes");
        case FREE_LOOK -> tr("FreeLook", "FreeLook");
        case OTHER_TIERS -> tr("Чужие тиры", "Player tiers");
        case AI_ASSISTANT -> tr("ИИ-помощник", "AI assistant");
        case ASPECT_RATIO -> "Aspect Ratio";
        case MOTION_BLUR -> "Motion Blur";
        case BETTER_NAME_VISIBILITY -> "Better Name Visibility";
        case OPTIMIZER -> "Optimizer";
        case LEGENDARY_VISUALS -> tr("Визуалы легендарок", "Legendary visuals");
        case SIZE_TIMER -> tr("Таймер размера", "Size timer");
        case SKINS -> "Skins";
        case INVENTORY_PROFILES -> tr("Раскладки инвентаря", "Inventory layouts");
        case INVENTORY_SEARCH -> tr("Поиск предметов", "Item search");
        case SCREENSHOT_ACTIONS -> tr("Скриншоты", "Screenshots");
        case COOLDOWNS -> tr("Перезарядки", "Cooldowns"); case MUSIC -> "Dynamic Island";
        case ARMOR -> tr("Броня", "Armor HUD"); case ITEM_COUNTER -> tr("Счётчик предметов", "Item Counter"); case NOTIFICATIONS -> tr("Уведомления", "Notifications");
        case CPS -> tr("Клики в секунду", "Clicks per second");
        case PERFORMANCE -> tr("Производительность", "Performance"); case SESSION -> tr("Статистика сессии", "Session Stats");
        case EFFECTS -> tr("Эффекты", "Effects"); case DEATH_RECAP -> tr("Последняя смерть", "Death Recap"); case CHAT_TOOLS -> "Chat Patches";
        case OPPONENT_COOLDOWNS -> tr("Чужие перезарядки", "Opponent Cooldowns");
        case LEGENDARY_SIZE -> tr("Размер предметов", "Item size");
        case LEGENDARY_SOUNDS -> tr("Приглушение ресурспака", "Resource Pack Volume");
        case BLOODSTONE_PACK -> tr("Ресурспак Bloodstone", "Bloodstone Pack");
        case ABILITY_GUIDE -> tr("Справочник способностей", "Ability Guide");
        case QUICK_COMMANDS -> tr("Быстрые команды", "Quick Commands");
        case WAYPOINTS -> tr("Метки", "Waypoints");
        case STREAMER -> "Streamer Mode";
        case ZOOM -> tr("Приближение", "Zoom");
        case DEATH_SCREENSHOT -> tr("Снимок смерти", "Death Screenshot");
        case CHAT_MENTIONS -> tr("Упоминания в чате", "Chat Mentions");
        case COOLDOWN_READY -> tr("Готовность способностей", "Cooldown Ready");
        case COMBAT_HUD -> tr("Боевой HUD", "Combat HUD");
        case MUSIC_DUCKING -> tr("Приглушение музыки", "Music Ducking");
        case DROP_GUARD -> tr("Защита от выбрасывания", "Drop Guard");
        case SLOT_LOCKS -> tr("Лок слоты", "Slot locks");
        case SHULKER_PREVIEW -> tr("Содержимое шалкера", "Shulker Preview");
        case CHAT_DRAFTS -> tr("Черновик чата", "Chat Drafts");
        case COORDINATE_LINKS -> tr("Координаты из чата", "Coordinate Links");
        case BACKGROUND_ALERTS -> tr("Фоновые уведомления", "Background Alerts");
        case DISCORD_PRESENCE -> "Discord Rich Presence";
        case WATERMARK -> tr("Ватермарк", "Watermark");
    }; }
    private String moduleDescription(Module m) {
        if (!cfg().serverAllowsModule(m.id)) return ru.bloodhelper.client.policy.RemoteModulePolicy.restrictionReason(m.id, ru());
        return switch (m) {
        
        
        
        
        case HOTBAR_MARKERS -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case HOTBAR_KEYS -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case TOTEM_ANIMATION -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case SCOREBOARD_CONTROL -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case HEALTH_DISPLAY -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case TITLES_CONTROL -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case ACTIONBAR_CONTROL -> tr("Настраиваемое локальное отображение.", "Custom local display.");
        case CHAT_CALCULATOR -> tr("Вычисления локально; результат не отправляется.", "Local calculations; no automatic chat message.");
        case TIME_CHANGER -> tr("День, вечер и ночь только для тебя.", "Local day, evening and night.");
        case WEATHER_CHANGER -> tr("Ясно, дождь или снег только визуально.", "Local clear skies, rain or snow.");
        case FULL_BRIGHT -> tr("Настраиваемая яркость окружения.", "Adjustable environment brightness.");
        case AMBIENCE -> tr("Окружение выбранного биома.", "The atmosphere of a selected biome.");
        
        
        
        
        
        
        case GENERAL_HUD -> tr("Восемь независимых показателей и нажатые клавиши.", "Independent metrics and pressed keys.");
        case REACH_DISPLAY -> tr("Расстояние до цели и удара — оригинальный Reach Display.", "Target and hit distance from the original Reach Display mod.");
        case COMBO_COUNTER -> tr("Последовательные подтверждённые удары по одной цели.", "Consecutive confirmed hits against one target.");
        case SATURATION -> tr("AppleSkin: насыщение, истощение и предпросмотр еды.", "AppleSkin: saturation, exhaustion and food preview.");
        case CROSSHAIR -> tr("Формы прицела, цвета и свой рисунок.", "Crosshair shapes, colors and pixel drawing.");
        case HITBOXES -> tr("Контуры, глаза и направление взгляда сущностей.", "Entity bounds, eye height and view direction.");
        case FREE_LOOK -> tr("Осмотр вокруг без поворота игрока.", "Look around without turning the player.");
        case OTHER_TIERS -> tr("Рейтинги из выбранного тир-листа.", "Player ratings from a selected tier list.");
        case AI_ASSISTANT -> tr("Локальная помощь по функциям клиента.", "Local help with client features.");
        case ASPECT_RATIO -> tr("Растяжение мира при родном разрешении.", "Stretch the world at your native resolution.");
        case MOTION_BLUR -> tr("Плавный след движения, чёткий интерфейс.", "Smooth motion trails with a crisp interface.");
        case BETTER_NAME_VISIBILITY -> tr("Цвет, яркость и видимость ников.", "Name color, brightness and visibility.");
case OPTIMIZER -> tr("Меньше лишней геометрии и эффектов.", "Less unnecessary geometry and effects.");
        case LEGENDARY_VISUALS -> tr("Следы способностей, зоны и подсветка лута.", "Ability trails, zones and dropped loot.");
        case SIZE_TIMER -> tr("Когда твой размер станет обычным.", "When your size returns to normal.");
        case BLOODSTONE_CIRCLES -> tr("Цветные круги вместо значков ролей в табе и над головой.","Colored circles replace role icons in tab and nameplates.");
        case LOGIN_GUARD -> tr("Скрывает пароль при вводе команд входа.", "Hides passwords while typing login commands.");
        case HEADS -> tr("Головы игроков в чате и табе, без дубликатов.", "Player heads in chat and tab, without duplicates.");
        case SKINS -> tr("Персонажи в F5 и костюмы других игроков с BloodHelper.", "Third-person costumes shared with other BloodHelper players.");
        case INVENTORY_PROFILES -> tr("Раскладки инвентаря", "Inventory layouts");
        case INVENTORY_SEARCH -> tr("Ctrl+F в инвентаре и открытом сундуке.", "Ctrl+F in your inventory and open containers.");
        case SCREENSHOT_ACTIONS -> tr("F2: сохранить снимок, скопировать по кнопке.", "F2: save a screenshot, click to copy.");
        
        
        
        
        case COMMAND_LAYOUT -> tr("Команды работают и в русской раскладке.", "Fix commands typed in the Russian keyboard layout.");

        case COOLDOWNS -> tr("Серверные перезарядки предметов.", "Server item cooldowns.");
        case OPPONENT_COOLDOWNS -> tr("Работает только в одиночной игре.", "Works only in single-player.");
        case LEGENDARY_SIZE -> tr("Размер выбранных предметов в руках.", "Size of selected held items.");
        case LEGENDARY_SOUNDS -> tr("Громкость легендарок и килл-эффектов.", "Weapon and kill-effect sound volume.");
        case BLOODSTONE_PACK -> tr("Все ресурспаки сервера, без лишних запросов.", "All server packs, without repeated prompts.");
        case ABILITY_GUIDE -> tr("Описания легендарок и свои заметки.", "Item ability descriptions and personal notes.");
        case QUICK_COMMANDS -> tr("Четыре сообщения или команды по СКМ.", "Four messages or commands on middle click.");
        case WAYPOINTS -> tr("Личные метки, направление и расстояние.", "Personal markers, direction and distance.");
        case STREAMER -> tr("Скрытие личных данных во время записи.", "Hide private details while recording.");
        case ZOOM -> tr("Плавное приближение по клавише.", "Smooth zoom with a configurable key.");
        case DEATH_SCREENSHOT -> tr("Автоматический снимок при смерти.", "Automatically save a screenshot on death.");
        case CHAT_MENTIONS -> tr("Подсветка и сигнал при обращении по нику.", "Highlight and alert when your name is mentioned.");
        case COOLDOWN_READY -> tr("Подскажет, когда можно использовать снова.", "Know when an item is ready to use again.");
        case CPS -> tr("Счётчик кликов мыши.", "Mouse click counter.");
        case COMBAT_HUD -> tr("Таймер PvP и боевое расположение HUD.", "PvP timer and combat HUD placement.");
        case MUSIC_DUCKING -> tr("Музыка тише во время боя.", "Lower music volume during combat.");
        case DROP_GUARD -> tr("Защита выбранных предметов от случайного Q.", "Protect selected items from accidental drops.");
        case SLOT_LOCKS -> tr("Alt + ЛКМ: защита слотов от перемещения и выбрасывания.", "Alt + left click: lock slots against moving and dropping.");
        case SHULKER_PREVIEW -> tr("Предметы внутри шалкера при наведении.", "Shulker contents on hover.");
        case CHAT_DRAFTS -> tr("Сохранение недописанного сообщения.", "Keep your unfinished chat message.");
        case COORDINATE_LINKS -> tr("Создание метки по координатам в чате.", "Create a waypoint from chat coordinates.");
        case BACKGROUND_ALERTS -> tr("Уведомления, пока игра не в фокусе.", "Desktop alerts while the game is unfocused.");
        case DISCORD_PRESENCE -> tr("BloodHelper в Discord: сервер, ник и время игры.", "BloodHelper on Discord: server, nickname and session time.");
        case WATERMARK -> tr("Островок с надписью и показателями.", "An island with your text and live metrics.");
        case MUSIC -> tr("Музыка, управление и текст песни.", "Music, playback controls and lyrics.");
        case ARMOR -> tr("Прочность надетой брони.", "Equipped armor durability.");
        case ITEM_COUNTER -> tr("Запас выбранных предметов.", "Selected item counts.");
        case NOTIFICATIONS -> tr("Предупреждения, готовность и сигналы.", "Warnings, readiness and alerts.");
        case PERFORMANCE -> tr("FPS, задержка и время кадра.", "FPS, ping and frame time.");
        case SESSION -> tr("Статистика текущей игровой сессии.", "Current game session statistics.");
        case EFFECTS -> tr("Активные эффекты и время действия.", "Active effects and remaining time.");
        case DEATH_RECAP -> tr("Снаряжение и события перед смертью.", "Equipment and events before death.");
        case CHAT_TOOLS -> tr("История, упоминания и черновики.", "History, mentions and drafts.");
    }; }
    private boolean enabled(Module m) {
        if (!cfg().serverAllowsModule(m.id)) return false;
        return switch (m) {
        
        
        
        
        case HOTBAR_MARKERS -> cfg().hudItemControls.hotbar.markersEnabled;
        case HOTBAR_KEYS -> cfg().hudItemControls.hotbar.keysEnabled;
        case TOTEM_ANIMATION -> cfg().hudItemControls.totem.enabled;
        case SCOREBOARD_CONTROL -> cfg().hudItemControls.scoreboard.enabled;
        case HEALTH_DISPLAY -> cfg().hudItemControls.health.enabled;
        case TITLES_CONTROL -> cfg().hudItemControls.titles.enabled;
        case ACTIONBAR_CONTROL -> cfg().hudItemControls.actionbar.enabled;
        case CHAT_CALCULATOR -> cfg().chatCalculator.enabled;
        case TIME_CHANGER -> cfg().worldVisuals.timeEnabled;
        case WEATHER_CHANGER -> cfg().worldVisuals.weatherEnabled;
        case FULL_BRIGHT -> cfg().worldVisuals.fullBrightEnabled;
        case AMBIENCE -> cfg().worldVisuals.ambienceEnabled;
        
        
        
        
        
        
        case GENERAL_HUD -> cfg().generalHud.enabled;
        case REACH_DISPLAY -> cfg().reachDisplay.enabled;
        case COMBO_COUNTER -> cfg().comboCounter.enabled;
        case SATURATION -> cfg().saturation.enabled;
        case CROSSHAIR -> cfg().crosshair.enabled;
        case HITBOXES -> cfg().hitboxes.enabled;
        case FREE_LOOK -> cfg().freeLook.enabled;
        case OTHER_TIERS -> cfg().otherTiers.enabled;
        case AI_ASSISTANT -> cfg().aiAssistant.enabled;
        case ASPECT_RATIO -> cfg().aspectRatio.enabled;
        case MOTION_BLUR -> cfg().motionBlur.enabled;
        case BETTER_NAME_VISIBILITY -> cfg().betterNameVisibility.enabled;
case OPTIMIZER -> cfg().optimizer.enabled;
        case LEGENDARY_VISUALS -> cfg().legendaryVisuals.enabled;
        case SIZE_TIMER -> cfg().sizeTimer.enabled;
        case BLOODSTONE_CIRCLES -> cfg().bloodstoneCircles.enabled;
        case LOGIN_GUARD -> cfg().loginGuard;
        case HEADS -> cfg().heads.enabled;
        case SKINS -> cfg().skins.enabled;
        case INVENTORY_PROFILES -> cfg().inventoryProfiles;
        case INVENTORY_SEARCH -> cfg().inventorySearch;
        case SCREENSHOT_ACTIONS -> cfg().screenshotActions;
        
        
        
        
        case COMMAND_LAYOUT -> cfg().commandLayout;

        case COOLDOWNS -> cfg().cooldowns.enabled; case MUSIC -> cfg().music.enabled;
        case ARMOR -> cfg().armor.enabled; case ITEM_COUNTER -> cfg().itemCounter.enabled;
        case NOTIFICATIONS -> cfg().notifications.enabled; case PERFORMANCE -> cfg().performance.enabled;
        case EFFECTS -> cfg().effects.enabled; case SESSION -> cfg().session.enabled;
        case DEATH_RECAP -> cfg().deathRecap.enabled; case CHAT_TOOLS -> cfg().chatTools.enabled;
        case OPPONENT_COOLDOWNS -> cfg().opponentCooldowns.enabled;
        case LEGENDARY_SIZE -> cfg().legendarySize.enabled;
        case LEGENDARY_SOUNDS -> cfg().legendarySounds.enabled;
        case BLOODSTONE_PACK -> cfg().resourcePack.enabled;
        case ABILITY_GUIDE -> cfg().abilityGuide.enabled;
        case QUICK_COMMANDS -> cfg().quickCommands.enabled;
        case WAYPOINTS -> cfg().waypoints.enabled;
        case STREAMER -> cfg().streamer.enabled;
        case ZOOM -> cfg().zoom.enabled;
        case DEATH_SCREENSHOT -> cfg().deathScreenshot.enabled;
        case CHAT_MENTIONS -> cfg().chatMentions.enabled;
        case COOLDOWN_READY -> cfg().cooldownReady.enabled;
        case CPS -> cfg().cps.enabled;
        case COMBAT_HUD -> cfg().combatHud.enabled;
        case MUSIC_DUCKING -> cfg().musicDucking.enabled;
        case DROP_GUARD -> cfg().dropGuard.enabled;
        case SLOT_LOCKS -> cfg().slotLocks.enabled;
        case SHULKER_PREVIEW -> cfg().shulkerPreview.enabled;
        case CHAT_DRAFTS -> cfg().chatDrafts.enabled;
        case COORDINATE_LINKS -> cfg().coordinateLinks.enabled;
        case BACKGROUND_ALERTS -> cfg().backgroundAlerts.enabled;
        case DISCORD_PRESENCE -> cfg().discordPresence.enabled;
        case WATERMARK -> cfg().watermark.enabled;
    }; }
    private void toggleModule(Module m) {
        if (!cfg().serverAllowsModule(m.id)) return;
        switch (m) {
        
        
        
        
        case HOTBAR_MARKERS -> cfg().hudItemControls.hotbar.markersEnabled = !cfg().hudItemControls.hotbar.markersEnabled;
        case HOTBAR_KEYS -> cfg().hudItemControls.hotbar.keysEnabled = !cfg().hudItemControls.hotbar.keysEnabled;
        case TOTEM_ANIMATION -> cfg().hudItemControls.totem.enabled = !cfg().hudItemControls.totem.enabled;
        case SCOREBOARD_CONTROL -> cfg().hudItemControls.scoreboard.enabled = !cfg().hudItemControls.scoreboard.enabled;
        case HEALTH_DISPLAY -> cfg().hudItemControls.health.enabled = !cfg().hudItemControls.health.enabled;
        case TITLES_CONTROL -> cfg().hudItemControls.titles.enabled = !cfg().hudItemControls.titles.enabled;
        case ACTIONBAR_CONTROL -> cfg().hudItemControls.actionbar.enabled = !cfg().hudItemControls.actionbar.enabled;
        case CHAT_CALCULATOR -> cfg().chatCalculator.enabled = !cfg().chatCalculator.enabled;
        case TIME_CHANGER -> cfg().worldVisuals.timeEnabled = !cfg().worldVisuals.timeEnabled;
        case WEATHER_CHANGER -> cfg().worldVisuals.weatherEnabled = !cfg().worldVisuals.weatherEnabled;
        case FULL_BRIGHT -> cfg().worldVisuals.fullBrightEnabled = !cfg().worldVisuals.fullBrightEnabled;
        case AMBIENCE -> cfg().worldVisuals.ambienceEnabled = !cfg().worldVisuals.ambienceEnabled;
        
        
        
        
        
        
            case GENERAL_HUD -> cfg().generalHud.enabled = !cfg().generalHud.enabled;
        case REACH_DISPLAY -> cfg().reachDisplay.enabled = !cfg().reachDisplay.enabled;
        case COMBO_COUNTER -> cfg().comboCounter.enabled = !cfg().comboCounter.enabled;
        case SATURATION -> cfg().saturation.enabled = !cfg().saturation.enabled;
        case CROSSHAIR -> cfg().crosshair.enabled = !cfg().crosshair.enabled;
        case HITBOXES -> { cfg().hitboxes.enabled = !cfg().hitboxes.enabled; ru.bloodhelper.client.modules.VisualHitboxes.visible(); }
        case FREE_LOOK -> cfg().freeLook.enabled = !cfg().freeLook.enabled;
        case OTHER_TIERS -> cfg().otherTiers.enabled = !cfg().otherTiers.enabled;
        case AI_ASSISTANT -> { cfg().aiAssistant.enabled = !cfg().aiAssistant.enabled; if (!cfg().aiAssistant.enabled) assistant.close(); }
            case ASPECT_RATIO -> cfg().aspectRatio.enabled = !cfg().aspectRatio.enabled;
            case MOTION_BLUR -> cfg().motionBlur.enabled = !cfg().motionBlur.enabled;
            case BETTER_NAME_VISIBILITY -> cfg().betterNameVisibility.enabled = !cfg().betterNameVisibility.enabled;
case OPTIMIZER -> cfg().optimizer.enabled = !cfg().optimizer.enabled;
            case LEGENDARY_VISUALS -> { cfg().legendaryVisuals.enabled = !cfg().legendaryVisuals.enabled; ru.bloodhelper.client.visuals.LegendaryVisuals.reset(); }
            case SIZE_TIMER -> { cfg().sizeTimer.enabled = !cfg().sizeTimer.enabled; ru.bloodhelper.client.modules.SizeTimerModule.reset(); }
            case BLOODSTONE_CIRCLES -> cfg().bloodstoneCircles.enabled = !cfg().bloodstoneCircles.enabled;
            case LOGIN_GUARD -> cfg().loginGuard = !cfg().loginGuard;
            case HEADS -> cfg().heads.enabled = !cfg().heads.enabled;
            case SKINS -> cfg().skins.enabled = !cfg().skins.enabled;
        case INVENTORY_PROFILES -> cfg().inventoryProfiles = !cfg().inventoryProfiles;
        case INVENTORY_SEARCH -> cfg().inventorySearch = !cfg().inventorySearch;
            case SCREENSHOT_ACTIONS -> cfg().screenshotActions = !cfg().screenshotActions;
        
        
        
        
        case COMMAND_LAYOUT -> cfg().commandLayout = !cfg().commandLayout;

            case COOLDOWNS -> cfg().cooldowns.enabled = !cfg().cooldowns.enabled;
            case OPPONENT_COOLDOWNS -> cfg().opponentCooldowns.enabled = !cfg().opponentCooldowns.enabled;
            case LEGENDARY_SIZE -> cfg().legendarySize.enabled = !cfg().legendarySize.enabled;
            case LEGENDARY_SOUNDS -> cfg().legendarySounds.enabled = !cfg().legendarySounds.enabled;
            case BLOODSTONE_PACK -> cfg().resourcePack.enabled = !cfg().resourcePack.enabled;
            case ABILITY_GUIDE -> cfg().abilityGuide.enabled = !cfg().abilityGuide.enabled;
            case QUICK_COMMANDS -> cfg().quickCommands.enabled = !cfg().quickCommands.enabled;
            case WAYPOINTS -> cfg().waypoints.enabled = !cfg().waypoints.enabled;
            case STREAMER -> cfg().streamer.enabled = !cfg().streamer.enabled;
            case ZOOM -> cfg().zoom.enabled = !cfg().zoom.enabled;
            case DEATH_SCREENSHOT -> cfg().deathScreenshot.enabled = !cfg().deathScreenshot.enabled;
            case CHAT_MENTIONS -> cfg().chatMentions.enabled = !cfg().chatMentions.enabled;
            case COOLDOWN_READY -> cfg().cooldownReady.enabled = !cfg().cooldownReady.enabled;
            case CPS -> cfg().cps.enabled = !cfg().cps.enabled;
            case COMBAT_HUD -> {
                cfg().combatHud.enabled = !cfg().combatHud.enabled;
                if (cfg().combatHud.enabled && !cfg().pvp.enabled && !cfg().combatHud.useCombatLayout) cfg().pvp.enabled = true;
            }
            case MUSIC_DUCKING -> cfg().musicDucking.enabled = !cfg().musicDucking.enabled;
            case DROP_GUARD -> { cfg().dropGuard.enabled = !cfg().dropGuard.enabled; DropGuardModule.reset(); }
        case SLOT_LOCKS -> cfg().slotLocks.enabled = !cfg().slotLocks.enabled;
            case SHULKER_PREVIEW -> cfg().shulkerPreview.enabled = !cfg().shulkerPreview.enabled;
            case CHAT_DRAFTS -> cfg().chatDrafts.enabled = !cfg().chatDrafts.enabled;
            case COORDINATE_LINKS -> cfg().coordinateLinks.enabled = !cfg().coordinateLinks.enabled;
            case BACKGROUND_ALERTS -> cfg().backgroundAlerts.enabled = !cfg().backgroundAlerts.enabled;
            case DISCORD_PRESENCE -> cfg().discordPresence.enabled = !cfg().discordPresence.enabled;
            case WATERMARK -> cfg().watermark.enabled = !cfg().watermark.enabled;
            case MUSIC -> cfg().music.enabled = !cfg().music.enabled;
            case ARMOR -> cfg().armor.enabled = !cfg().armor.enabled;
            case ITEM_COUNTER -> cfg().itemCounter.enabled = !cfg().itemCounter.enabled;
            case NOTIFICATIONS -> cfg().notifications.enabled = !cfg().notifications.enabled;
            case PERFORMANCE -> cfg().performance.enabled = !cfg().performance.enabled;
            case SESSION -> cfg().session.enabled = !cfg().session.enabled;
            case EFFECTS -> cfg().effects.enabled = !cfg().effects.enabled;
            case DEATH_RECAP -> cfg().deathRecap.enabled = !cfg().deathRecap.enabled;
            case CHAT_TOOLS -> cfg().chatTools.enabled = !cfg().chatTools.enabled;
        }
        save();
    }
    private boolean matches(Module m, String query) {
        if (m == Module.CHAT_TOOLS && (matches(Module.CHAT_MENTIONS, query)
                || matches(Module.CHAT_DRAFTS, query) || matches(Module.COORDINATE_LINKS, query))) return true;
        if (m == Module.NOTIFICATIONS && (matches(Module.COOLDOWN_READY, query)
                || matches(Module.CHAT_MENTIONS, query) || matches(Module.BACKGROUND_ALERTS, query))) return true;
        String alias = switch (m) {
        
        
        
        
        case HOTBAR_MARKERS -> "метки хотбара hotbar markers";
        case HOTBAR_KEYS -> "клавиши хотбара hotbar keys";
        case TOTEM_ANIMATION -> "анимация тотема totem animation";
        case SCOREBOARD_CONTROL -> "серверное табло scoreboard";
        case HEALTH_DISPLAY -> "отображение здоровья health display";
        case TITLES_CONTROL -> "серверные заголовки server titles";
        case ACTIONBAR_CONTROL -> "строка действий actionbar";
        case CHAT_CALCULATOR -> "калькулятор в чате chat calculator";
        case TIME_CHANGER -> "time changer время день ночь вечер";
        case WEATHER_CHANGER -> "weather changer погода дождь снег ясно";
        case FULL_BRIGHT -> "fullbright bright яркость освещение";
        case AMBIENCE -> "ambience biome биом окружение бледный лес";
        
        
        
        
        
        case COMMAND_LAYOUT -> "транслит раскладка русский английский команды translit keyboard layout command";

            case GENERAL_HUD -> "fps cps ram compass playtime days keystrokes speed фпс кпс озу компас время дни клавиши скорость";
        case REACH_DISPLAY -> "reach distance reachdisplay расстояние удар рич";
        case COMBO_COUNTER -> "combo комбо серия ударов";
        case SATURATION -> "appleskin saturation food hunger насыщение сытость голод еда";
        case CROSSHAIR -> "crosshair прицел крест точка круг пиксели lunar лунар";
        case HITBOXES -> "hitboxes хитбоксы контуры границы";
        case FREE_LOOK -> "freelook free look perspective свободный взгляд камера";
        case OTHER_TIERS -> "tiers cis mctiers pvptiers atiers mytiers тиры рейтинг";
        case AI_ASSISTANT -> "ai assistant ии помощник нейросеть qwen помощь справка локально модель";
            case BETTER_NAME_VISIBILITY -> "better name visibility ник ники видимость яркость цвет за блоками nametag fullbright background distant";
            case ASPECT_RATIO -> "aspect ratio rescale stretch растяг соотношение сторон 4:3 5:4";
            case MOTION_BLUR -> "motion blur моушн моушин блюр размытие движение шлейф";
case OPTIMIZER -> "optimizer оптимизация фпс fps таблички трава папоротники тени частицы signs grass particles shadows";
            case BLOODSTONE_CIRCLES -> "bloodstone circles круги кружки роли значки icons";
            case LOGIN_GUARD -> "login guard password пароль вход регистрация скрытие blur";
            case HEADS -> "heads chat heads tab skins avatars головы игроки чат таб скины chatheads";
            case SKINS -> "скины персонажи руди верити chicken gun rudy verity veriti f5 skins";
        case INVENTORY_PROFILES -> "профили раскладки инвентарь хотбар предметы сортировка inventory hotbar layouts profiles sort";
        case INVENTORY_SEARCH -> "поиск предметов инвентарь сундук зачарования описание inventory chest search ctrl f";
            case SCREENSHOT_ACTIONS -> "скриншот редактор обрезать замазать стрелка буфер скопировать screenshot crop redact arrow clipboard f2";
            case LEGENDARY_VISUALS -> "ability trails loothighlight loot highlight следы зоны подсветка лута легендарки катана булава скалк посох теневой лук времени";
            case SIZE_TIMER -> "size timer shrink grow small big размер увеличен уменьшен таймер маленький большой";
            case COOLDOWNS -> "cooldowns кулдауны перезарядки предметы items";
            case OPPONENT_COOLDOWNS -> "opponent cooldowns legendary weapon ability player world чужие перезарядки кулдауны леги легендарные оружие умения способности игроки ники light mace лайт мейс";
            case LEGENDARY_SIZE -> "item size selected percent scale hand размер обычных предметов в руках";
            case LEGENDARY_SOUNDS -> "resource pack volume kill effects килл эффекты приглушение ресурспака legendary sounds volume weapon ability звуки громкость легендарных оружий леги способности " + LegendarySoundCatalog.searchTerms() + " " + ru.bloodhelper.client.modules.KillEffectSoundCatalog.searchTerms();
            case BLOODSTONE_PACK -> "bloodstone pack resource pack resourcepack server cache download preload texture ресурспак ресурс пак блудстоун текстуры скачать загрузка";
            case ABILITY_GUIDE -> "ability guide legendary lore notes справочник способности легендарки леги описание заметки";
            case QUICK_COMMANDS -> "quick commands radial wheel middle click быстрые команды колесо скм сообщения чат gg spawn";
            case WAYPOINTS -> "waypoints markers compass location метки точки компас координаты направление";
            case STREAMER -> "streamer mode privacy стример запись стрим личные данные скрыть ник чат координаты";
            case ZOOM -> "zoom зум приближение увеличение камера чувствительность sensitivity";
            case DEATH_SCREENSHOT -> "death screenshot снимок смерти скриншот фото галерея gallery";
            case CHAT_MENTIONS -> "chat mentions упоминания в чате ник имя обращение подсветка сигнал";
            case COOLDOWN_READY -> "cooldown ready кулдаун готовность способности готово окончание сигнал перезарядка";
            case CPS -> "cps clicks mouse клики мышь";
            case COMBAT_HUD -> "combat hud боевой худ бой пвп pvp timer таймер таймеры раскладка расположение layout";
            case MUSIC_DUCKING -> "music ducking приглушение музыки громкость бой pvp пвп volume audio 60";
            case DROP_GUARD -> "drop guard защита выбрасывание предмет q выбросить легендарка лега protect";
        case SLOT_LOCKS -> "lock slots слот слоты лок замок инвентарь закрепить защита предмет выбрасывание inventory alt";
            case SHULKER_PREVIEW -> "shulker preview шалкер шалкера содержимое контейнер предметы";
            case CHAT_DRAFTS -> "chat drafts чат черновик текст сообщение сохранить";
            case COORDINATE_LINKS -> "coordinate links coords координаты корды чат метки waypoint";
            case BACKGROUND_ALERTS -> "background alerts фоновые уведомления windows desktop окно свернуто свёрнуто пвп упоминание отключение";
            case DISCORD_PRESENCE -> "discord rich presence rpc minecraft дискорд активность статус сервер ник слушает трек";
            case WATERMARK -> "watermark ватермарк водяной знак надпись fps ping фпс пинг сервер время сессия онлайн";
            case MUSIC -> "dynamic island music музыка музыкальный островок lyrics тексты песни";
            case ARMOR -> "armor armour броня брони прочность durability percent points";
            case ITEM_COUNTER -> "item counter items предметы счетчик предметов счётчик предметов запас totem тотем pearl жемчуг apple яблоко arrow стрела опыт wind ветер";
            case NOTIFICATIONS -> "notifications alerts уведомления предупреждения sound звук effects эффекты";
            case PERFORMANCE -> "performance fps ping frametime frame time graph производительность фпс пинг задержка график кадр";
            case SESSION -> "session stats statistics сессия статистика сессии ffa smp meetups митап убийства kills deaths смерти kd streak серия время";
            case EFFECTS -> "effects potions эффекты зелья список длительность уровень";
            case DEATH_RECAP -> "combat timeline таймлайн история боя здоровье тотем события death recap deaths последняя смерть история смертей броня эффекты координаты";
            case CHAT_TOOLS -> "chat patches chatpatches tools history search timestamps copy чат история сообщений поиск время копирование повторы";
        };
        var category = ModuleCategory.forModule(m.id);
        return query.isBlank() || (moduleName(m).toLowerCase(Locale.ROOT) + " " + alias + " "
                + category.title(true).toLowerCase(Locale.ROOT) + " " + category.title(false).toLowerCase(Locale.ROOT)).contains(query);
    }
    private void modules(GuiGraphicsExtractor g) {
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        List<ModuleGroupLayout.Entry<Card>> entries = new ArrayList<>();
        for (Module module : Module.values()) {
            if (nestedModule(module) || isStaff(module) || !ru.bloodhelper.client.policy.RemoteModulePolicy.availableOffline(module.id)) continue;
            if (!matches(module, query)) continue;
            boolean open = expanded.contains(module);
            List<Row> rows;
            if (open) {
                rows = rows(module);
                retainedCards.put(module, rows);
            } else rows = retainedCards.getOrDefault(module, List.of());
            int bodyHeight = rows.stream().mapToInt(Row::height).sum();
            int shown = (int)Math.round(animateLayout(module.id + ".body", open ? bodyHeight : 0));
            if (!open && shown <= 0) { retainedCards.remove(module); rows = List.of(); }
            List<String> description=CustomFont.regular().wrap(moduleDescription(module),11,COLUMN_W-52);
            int descriptionExtra=Math.max(0,description.size()-1)*15;
            int headerHeight=CARD_BASE_HEIGHT+(int)Math.round(animateLayout(module.id+".description",open?descriptionExtra:0));
            int height = headerHeight + shown;
            entries.add(new ModuleGroupLayout.Entry<>(ModuleCategory.forModule(module.id),
                    new Card(module, 0, 0, height, headerHeight, description, rows), height));
        }
        var layout = ModuleGroupLayout.create(entries, CONTENT_TOP, COLUMN_W, 20);
        var settings = findSettings(query);
        int settingsTop = entries.isEmpty() ? CONTENT_TOP : layout.bottom() + 14;
        int settingsHeight = settings.stream().mapToInt(hit -> hit.row.height + 41).sum();
        maxScroll = Math.max(0, Math.max(layout.bottom(),settingsTop+settingsHeight) - CONTENT_BOTTOM);
        scroll = Math.clamp(scroll, 0, maxScroll);
        int renderedScroll = (int)Math.round(Math.clamp(animateLayout("module.scroll", scroll), 0, maxScroll));
        contentClip = true; g.enableScissor(180, CONTENT_TOP - 4, 773, CONTENT_BOTTOM);
        for (var header : layout.headers()) categoryHeader(g, header, header.y() - renderedScroll);
        for (var placement : layout.positions()) {
            Card source = placement.item();
            Card card = new Card(source.module, CONTENT_X + placement.x(), placement.y(), source.height, source.headerHeight, source.description, source.rows);
            renderCard(g, card, card.y - renderedScroll);
        }
        int settingY = settingsTop - renderedScroll;
        for (SettingHit setting : settings) {
            int h = setting.row.height + 31;
            if(visible(settingY,h)) {
                frame(g,CONTENT_X,settingY,568,h,5);
                String owner=setting.module==null?tr("Оформление", "Appearance"):moduleName(setting.module);
                label(g,owner+"  ›  "+setting.name,CONTENT_X+18,settingY+8,11,softAccent());
                g.fill(CONTENT_X+3,settingY+4,CONTENT_X+5,settingY+h-4,accent());
                setting.row.draw(g,CONTENT_X,settingY+28,568);
            }
            settingY+=h+10;
        }
        g.disableScissor(); contentClip = false;
        if (entries.isEmpty() && settings.isEmpty()) label(g, tr("Ничего не найдено", "No matching settings"), 208, 110, 14, MUTED);
        scrollbar(g, 773, CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, renderedScroll, maxScroll, contentBar);
    }
    private void categoryHeader(GuiGraphicsExtractor g, ModuleGroupLayout.Header header, int y) {
        if (!visible(y, ModuleGroupLayout.HEADER_HEIGHT)) return;
        String title = header.category().title(ru());
        UiIcons.draw(g, header.category().icon(), CONTENT_X + 1, y + 3, 14, softAccent());
        strong(g, title, CONTENT_X + 23, y + 3, 12, TEXT);
        int titleEnd = CONTENT_X + 23 + (int)Math.ceil(CustomFont.medium().width(title, 12));
        String count = Integer.toString(header.count());
        label(g, count, titleEnd + 9, y + 4, 10, FAINT);
        int lineStart = titleEnd + 21 + (int)Math.ceil(CustomFont.regular().width(count, 10));
        g.fill(lineStart, y + 10, CONTENT_X + COLUMN_W * 2 + 20, y + 11, ThemeColors.line());
    }
    private void renderCard(GuiGraphicsExtractor g, Card card, int y) {
        if (!visible(y, card.height)) return;
        int x = card.x, w = COLUMN_W;
        boolean open = expanded.contains(card.module), on = groupedModule(card.module) || enabled(card.module);
        String id = card.module.id;
        frame(g, x, y, w, card.height, 4);
        double hover = animate(id + ".hover", hovered(x + 1, y + 1, w - 51, 31) ? 1 : 0);
        if (hover > .01) rounded(g, x + 1, y + 1, w - 51, 30, 3, alpha(0x282A2F, (int)(100 * hover)));
        double opening = animate(id + ".open", open ? 1 : 0);
        int iconColor = blend(MUTED, softAccent(), Math.max(opening * .7, hover * .55));
        liftedIcon(g, moduleIcon(card.module), x + 13, y + 11, 17, iconColor, hover);
        strong(g, CustomFont.medium().ellipsize(moduleName(card.module), 14, w - 90), x + 40, y + 11 - lift(hover), 14, on ? TEXT : MUTED);
        int descriptionExtra=card.headerHeight-CARD_BASE_HEIGHT;
        if(descriptionExtra>0) {
            g.enableScissor(x+13,y+34,x+w-37,y+49+descriptionExtra);
            try { int lineY=y+35;for(String line:card.description){label(g,line,x+14,lineY,11,MUTED);lineY+=15;} }
            finally { g.disableScissor(); }
        } else label(g,fit(moduleDescription(card.module),11,w-52),x+14,y+35,11,MUTED);
        chevron(g, x + w - 28, y + 35, 13, opening, blend(FAINT, MUTED, opening));
        Runnable expand = () -> { if (!expanded.remove(card.module)) expanded.add(card.module); closeDropdown(); focus(null); };
        hit(id + ".header", x + 1, y + 1, w - 51, 30, groupedModule(card.module) ? expand : () -> toggleModule(card.module));
        hit(id + ".details", x + 1, y + 31, w - 2, card.headerHeight - 32, expand);
        hit(id + ".expand", x + 1, y + 31, w - 2, card.headerHeight - 32, expand);
        if (groupedModule(card.module)) {
            hit(id + ".open", x + w - 45, y + 1, 44, 30, expand);
        } else moduleSwitch(g, id + ".enabled", x + w - 41, y + 12, on, () -> toggleModule(card.module));
        if (opening > .01) g.fill(x + 14, y + card.headerHeight - 6, x + w - 14, y + card.headerHeight - 5, alpha(ThemeColors.line(), (int)(255 * opening)));
        int shown = card.height - card.headerHeight;
        drawRowsClipped(g, card.rows, x, y + card.headerHeight, w, shown, open);
    }
    private void chevron(GuiGraphicsExtractor g, int x, int y, int size, double opening, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x + size / 2f, y + size / 2f);
        g.pose().rotate((float)(-Math.PI * opening));
        UiIcons.draw(g, "chevron", -size / 2, -size / 2, size, color);
        g.pose().popMatrix();
    }
    private void drawRowsClipped(GuiGraphicsExtractor g, List<Row> rows, int x, int y, int width, int height, boolean interactive) {
        if (height <= 0) return;
        ClipArea before = detailClip;
        boolean wasInteractive = rowsInteractive;
        detailClip = currentClip().intersect(new ClipArea(x + 1, y, width - 2, height));
        rowsInteractive &= interactive;
        if (detailClip.empty()) { detailClip = before; rowsInteractive = wasInteractive; return; }
        g.enableScissor(detailClip.x, detailClip.y, detailClip.x + detailClip.w, detailClip.y + detailClip.h);
        try {
            int rowY = y;
            for (Row row : rows) {
                if (visible(rowY, row.height)) row.draw(g, x, rowY, width);
                rowY += row.height;
            }
        } finally {
            g.disableScissor(); detailClip = before; rowsInteractive = wasInteractive;
        }
    }
    private void section(List<Row> rows, String id, Consumer<List<Row>> build) {
        section(rows, id, advanced.contains(id), build);
    }
    private void section(List<Row> rows, String id, boolean open, Consumer<List<Row>> build) {
        if(indexingSettings){build.accept(rows);return;}
        List<Row> contents;
        if (open) {
            contents = new ArrayList<>(); build.accept(contents);
            retainedSections.put(id, List.copyOf(contents));
        } else contents = retainedSections.getOrDefault(id, List.of());
        int wanted = contents.stream().mapToInt(Row::height).sum();
        int height = (int)Math.round(animateLayout(id + ".height", open ? wanted : 0));
        if (!open && height <= 0) { retainedSections.remove(id); return; }
        List<Row> shown = contents;
        rows.add(new Row(height, (g,x,y,w) -> drawRowsClipped(g, shown, x, y, w, height, open)));
    }
    private String moduleIcon(Module module) { return switch (module) {
        
        
        
        
        case HOTBAR_MARKERS -> "hotbar";
        case HOTBAR_KEYS -> "keyboard";
        case TOTEM_ANIMATION -> "totem";
        case SCOREBOARD_CONTROL -> "scoreboard";
        case HEALTH_DISPLAY -> "heart";
        case TITLES_CONTROL -> "title";
        case ACTIONBAR_CONTROL -> "actionbar";
        case CHAT_CALCULATOR -> "chat";
        case TIME_CHANGER -> "clock";
        case WEATHER_CHANGER -> "weather";
        case FULL_BRIGHT -> "sun";
        case AMBIENCE -> "ambience";
        
        
        
        
        
        
        case GENERAL_HUD -> "grid";
        case REACH_DISPLAY -> "swords";
        case COMBO_COUNTER -> "swords";
        case SATURATION -> "effects";
        case CROSSHAIR -> "grid";
        case HITBOXES -> "grid";
        case FREE_LOOK -> "external";
        case OTHER_TIERS -> "stats";
        case AI_ASSISTANT -> "chat";
        case ASPECT_RATIO -> "grid";
        case MOTION_BLUR -> "effects";
        case BETTER_NAME_VISIBILITY -> "info";
case OPTIMIZER -> "performance";
        case LEGENDARY_VISUALS -> "effects";
        case SIZE_TIMER -> "clock";
        case BLOODSTONE_CIRCLES -> "circle";
        case LOGIN_GUARD -> "lock";
        case HEADS -> "heads";
        case SKINS -> "palette";
        case INVENTORY_PROFILES -> "grid";
        case INVENTORY_SEARCH -> "search"; case SCREENSHOT_ACTIONS -> "death";
        
        
        
        
        case COMMAND_LAYOUT -> "chat";

        case COOLDOWNS -> "clock"; case MUSIC -> "music"; case ARMOR -> "armor";
        case ITEM_COUNTER -> "modules"; case NOTIFICATIONS -> "bell";
        case CPS -> "performance";
        case PERFORMANCE -> "performance"; case SESSION -> "stats";
        case EFFECTS -> "effects"; case DEATH_RECAP -> "death"; case CHAT_TOOLS -> "chat";
        case OPPONENT_COOLDOWNS -> "clock";
        case LEGENDARY_SIZE -> "swords";
        case LEGENDARY_SOUNDS -> "volume";
        case BLOODSTONE_PACK -> "grid";
        case ABILITY_GUIDE -> "info";
        case QUICK_COMMANDS -> "chat";
        case WAYPOINTS -> "external";
        case STREAMER -> "shield";
        case ZOOM -> "search";
        case DEATH_SCREENSHOT -> "death";
        case CHAT_MENTIONS -> "chat";
        case COOLDOWN_READY -> "check";
        case COMBAT_HUD -> "swords";
        case MUSIC_DUCKING -> "volume";
        case DROP_GUARD -> "shield";
        case SLOT_LOCKS -> "shield";
        case SHULKER_PREVIEW -> "grid";
        case CHAT_DRAFTS -> "chat";
        case COORDINATE_LINKS -> "external";
        case BACKGROUND_ALERTS -> "bell";
        case DISCORD_PRESENCE -> "chat";
        case WATERMARK -> "info";
    }; }
    private void moduleSwitch(GuiGraphicsExtractor g, String id, int x, int y, boolean on, Runnable action) {
        double active = animate(id + ".active", on ? 1 : 0);
        double hot = animate(id + ".hover", hovered(x - 3, y - 4, 36, 24) ? 1 : 0);
        double down = pressed(id);
        int track = blend(blend(ThemeColors.light()?0xFFD1D8E2:0xFF30343D, accent(), active), 0xFF080A0E, down * .12);
        int rim = ThemeColors.light()?0xFF7C8796:blend(0xFF555B66, blend(accent(), 0xFF080A0E, .18), active);
        border(g, x, y, 30, 16, 8, track, blend(rim, 0xFFD6DAE2, hot * .14));
        int knob = blend(ThemeColors.light()?0xFF536071:0xFFBAC0CB, switchKnobColor(accent()), active);
        // The knob stays centred in its track while travelling; a light theme
        // gets a dark enabled knob instead of white-on-white ambiguity.
        g.pose().pushMatrix();
        g.pose().translate((float)(x + 8 + active * 14), y + 8);
        float knobScale = (float)(1 - down * .08);
        g.pose().scale(knobScale, knobScale);
        rounded(g, -6, -6, 12, 12, 6, knob);
        g.pose().popMatrix();
        hit(id, x - 3, y - 4, 36, 24, action);
    }
    private static int switchKnobColor(int trackColor) {
        double luminance = (.2126 * ((trackColor >>> 16) & 255)
                + .7152 * ((trackColor >>> 8) & 255) + .0722 * (trackColor & 255)) / 255;
        return luminance > .55 ? 0xFF17202C : 0xFFF7F8FA;
    }

    private static boolean groupedModule(Module m) { return m == Module.CHAT_TOOLS || m == Module.NOTIFICATIONS; }
    private static boolean nestedModule(Module m) {
        return m == Module.CHAT_MENTIONS || m == Module.CHAT_DRAFTS || m == Module.COORDINATE_LINKS
                || m == Module.COOLDOWN_READY || m == Module.BACKGROUND_ALERTS;
    }
    private Row featureToggle(Module m, String name) {
        return bool(m.id + ".enabled", name, tr("Включается отдельно", "Enabled independently"),
                () -> enabled(m), value -> { if (value != enabled(m)) toggleModule(m); });
    }
    private void featureSection(List<Row> rows, String id, String title, Module feature) {
        rows.add(disclosure(id, title));
        section(rows, id, contents -> {
            contents.add(featureToggle(feature, title));
            contents.addAll(moduleRows(feature));
        });
    }
    private List<Row> rows(Module m) {
        if (m == Module.CROSSHAIR) {
            List<Row> r = new ArrayList<>(); var p = cfg().crosshair;
            r.add(new Row(40, (g,x,y,w) -> button(g,"crosshair.editor",x+18,y+2,w-36,29,
                    tr("Формы и редактор прицела", "Shapes and crosshair editor"), () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.CrosshairScreen(this)))));
            r.add(choice("crosshair.mode", tr("Режим", "Mode"), "", () -> p.mode, v -> p.mode=v,
                    new String[]{"SIMPLE","PRESET","CUSTOM"}, new String[]{tr("Обычный","Simple"),tr("Готовый","Preset"),tr("Рисунок","Custom")}));
            r.add(slider("crosshair.size", tr("Длина / радиус", "Length / radius"), "", () -> p.size, v -> p.size=(int)v, 1, 12, 1, " px"));
            r.add(slider("crosshair.thickness", tr("Толщина", "Thickness"), "", () -> p.thickness, v -> p.thickness=(int)v, 1, 6, 1, " px"));
            r.add(slider("crosshair.gap", tr("Зазор", "Gap"), "", () -> p.gap, v -> p.gap=(int)v, 0, 10, 1, " px"));
            r.add(bool("crosshair.dot", tr("Точка в центре", "Center dot"), "", () -> p.dot, v -> p.dot=v));
            r.add(slider("crosshair.dotSize", tr("Размер точки", "Dot size"), "", () -> p.dotSize, v -> p.dotSize=(int)v, 1, 6, 1, " px"));
            r.add(slider("crosshair.scale", tr("Масштаб", "Scale"), "", () -> p.scale, v -> p.scale=v, .5, 4, .25, "×"));
            r.add(choice("crosshair.colorMode", tr("Цветовой режим", "Color mode"), "", () -> p.colorMode, v -> p.colorMode=v,
                    new String[]{"STATIC","INVERT","DYNAMIC","CHROMA"}, new String[]{tr("Один цвет","Static"),tr("Ванильная инверсия","Vanilla inversion"),tr("По цели","Dynamic"),tr("Радуга","Chroma")}));
            r.add(effectColor("crosshair.color", tr("Основной цвет", "Default color"), () -> p.color, v -> p.color=v));
            r.add(effectColor("crosshair.enemyColor", tr("Враг", "Enemy"), () -> p.enemyColor, v -> p.enemyColor=v));
            r.add(effectColor("crosshair.friendlyColor", tr("Союзник / мирный моб", "Friendly / passive mob"), () -> p.friendlyColor, v -> p.friendlyColor=v));
            r.add(slider("crosshair.opacity", tr("Непрозрачность", "Opacity"), "", () -> p.opacity*100, v -> p.opacity=v/100, 5, 100, 1, "%"));
            r.add(slider("crosshair.outline", tr("Обводка", "Outline"), "", () -> p.outline, v -> p.outline=(int)v, 0, 3, 1, " px"));
            r.add(effectColor("crosshair.outlineColor", tr("Цвет обводки", "Outline color"), () -> p.outlineColor, v -> p.outlineColor=v));
            r.add(bool("crosshair.showInF5", tr("Показывать в F5", "Show in F5"), "", () -> p.showInF5, v -> p.showInF5=v));
            r.add(info(tr("Индикатор перезарядки удара остаётся ванильным.", "The vanilla attack cooldown indicator stays visible.")));
            return r;
        }
        if (m == Module.GENERAL_HUD) {
            List<Row> r = new ArrayList<>();
            for (var metric : ru.bloodhelper.client.config.GeneralHudSettings.Metric.values()) {
                var p = cfg().generalHud.get(metric); String id = "generalHud." + metric.key();
                r.add(bool(id, tr(metric.ru, metric.en), tr("Отдельный элемент HUD", "Independent HUD widget"), () -> p.enabled, v -> p.enabled = v));
                if (metric == ru.bloodhelper.client.config.GeneralHudSettings.Metric.KEYS)
                    r.add(choice("generalHud.keysStyle", tr("Вид клавиш", "Key style"),
                            tr("Плашки или буквы с обводкой", "Keycaps or outlined letters"),
                            () -> cfg().generalHud.keysStyle, v -> cfg().generalHud.keysStyle = v,
                            new String[]{"KEYCAPS", "LETTERS"}, new String[]{tr("Плашки", "Keycaps"), tr("Буквы", "Letters")}));
                r.add(disclosure(id + ".placement", tr("Настроить: ", "Configure: ") + tr(metric.ru, metric.en)));
                section(r, id + ".placement", extra -> widgetSettings(extra, id, p));
            }
            r.add(info(tr("ОЗУ — занято / лимит памяти Java, без отдельного процесса ИИ.", "RAM shows the Java heap; the local AI model uses separate memory."),
                    tr("Время — текущая сессия; день — время, сообщённое сервером.", "Time is this session; world day is reported by the server.")));
            return r;
        }
        if (m == Module.REACH_DISPLAY) {
            List<Row> r = new ArrayList<>();
            r.add(info(ru.bloodhelper.client.compat.ExternalHudMods.reachName(), ru.bloodhelper.client.compat.ExternalHudMods.reachStatus(ru())));
            r.add(info(tr("Включение — здесь. Вид и положение — в настройках мода.", "Enable here. Configure appearance and position in the mod."),
                    tr("Расстояние измеряет оригинальный мод; дальность атак не меняется.", "Distance is measured by the original mod; attack reach is unchanged.")));
            if (ru.bloodhelper.client.compat.ExternalHudMods.reachAvailable())
                r.add(new Row(42, (g,x,y,w) -> button(g,"reachDisplay.nativeSettings",x+18,y+3,w-36,29,
                        tr("Открыть настройки мода", "Open mod settings"), () -> ru.bloodhelper.client.compat.ExternalHudMods.openReachSettings(this))));
            else r.add(info(tr("Установи JAR-файлы из папки mods комплекта и перезапусти игру.", "Install the bundle's mods folder JARs and restart the game.")));
            return r;
        }
        if (m == Module.SATURATION) {
            List<Row> r = new ArrayList<>(); var p = cfg().saturation;
            r.add(info(ru.bloodhelper.client.compat.ExternalHudMods.appleStatus(ru()),
                    tr("Настоящий AppleSkin: насыщение поверх полоски голода.", "Original AppleSkin: saturation over the hunger bar.")));
            r.add(bool("saturation.exhaustion", tr("Истощение", "Exhaustion"), "", () -> p.exhaustion, v -> p.exhaustion = v));
            r.add(bool("saturation.foodPreview", tr("Предпросмотр еды", "Food preview"), tr("Сколько голода и насыщения восстановит еда", "Food's hunger and saturation restoration"), () -> p.foodPreview, v -> p.foodPreview = v));
            r.add(bool("saturation.healthPreview", tr("Предпросмотр лечения", "Healing preview"), "", () -> p.healthPreview, v -> p.healthPreview = v));
            r.add(bool("saturation.tooltips", tr("Пищевая ценность в подсказках", "Food values in tooltips"), "", () -> p.tooltips, v -> p.tooltips = v));
            r.add(bool("saturation.tooltipsAlways", tr("Подсказки без Shift", "Tooltips without Shift"), "", () -> p.tooltipsAlways, v -> p.tooltipsAlways = v));
            r.add(bool("saturation.offhand", tr("Учитывать еду во второй руке", "Include offhand food"), "", () -> p.offhand, v -> p.offhand = v));
            r.add(info(tr("Точное насыщение и истощение требуют AppleSkin на сервере.", "Accurate saturation and exhaustion require server-side AppleSkin."),
                    tr("Без него используются доступные клиенту данные.", "Otherwise the available client data is used.")));
            return r;
        }
        if (m == Module.COMBO_COUNTER) {
            List<Row> r = new ArrayList<>(); var p = cfg().comboCounter;
            r.add(bool(m.id + ".playersOnly", tr("Только игроки", "Players only"), "", () -> p.playersOnly, v -> p.playersOnly = v));
            r.add(slider(m.id + ".timeout", tr("Сброс после паузы", "Reset after pause"), "", () -> p.timeoutSeconds, v -> p.timeoutSeconds = (int)v, 1, 15, 1, tr(" с", " s")));
            r.add(info(tr("Только ближние удары с подтверждением урона.", "Only melee hits with a damage confirmation."), tr("Попадания с неуказанным сервером атакующим не учитываются.", "Hits without a server-reported attacker are not counted.")));
            widgetSettings(r, m.id, p); return r;
        }
        if (m == Module.FREE_LOOK) {
            List<Row> r = new ArrayList<>(); var p = cfg().freeLook;
            r.add(info(tr("Клавиша: ", "Key: ") + ru.bloodhelper.client.modules.FreeLookModule.keyName(), tr("Меняется в Minecraft → Управление → BloodHelper.", "Change in Minecraft → Controls → BloodHelper.")));
            r.add(bool("freeLook.toggle", tr("Переключение нажатием", "Toggle on press"), tr("Выключено — удерживать клавишу", "Off: hold the key"), () -> p.toggle, v -> p.toggle = v));
            r.add(slider("freeLook.sensitivity", tr("Чувствительность камеры", "Camera sensitivity"), "", () -> p.sensitivity, v -> p.sensitivity = v, .1, 2, .05, "×"));
            return r;
        }
        if (m == Module.HITBOXES) {
            List<Row> r = new ArrayList<>(); var p = cfg().hitboxes;
            r.add(info(tr("F3+B скрывает и показывает хитбоксы, сохраняя модуль включённым.", "F3+B hides/shows hitboxes without disabling the module.")));
            r.add(bool("hitboxes.boxes", tr("Контуры хитбоксов", "Bounding boxes"), "", () -> p.boxes, v -> p.boxes = v));
            r.add(bool("hitboxes.players", tr("Игроки", "Players"), "", () -> p.players, v -> p.players = v));
            r.add(bool("hitboxes.mobs", tr("Мобы", "Mobs"), "", () -> p.mobs, v -> p.mobs = v));
            r.add(bool("hitboxes.items", tr("Предметы", "Items"), "", () -> p.items, v -> p.items = v));
            r.add(bool("hitboxes.projectiles", tr("Снаряды", "Projectiles"), "", () -> p.projectiles, v -> p.projectiles = v));
            r.add(bool("hitboxes.others", tr("Прочие сущности", "Other entities"), tr("Например, лодки и вагонетки", "For example boats and minecarts"), () -> p.others, v -> p.others = v));
            r.add(bool("hitboxes.eyeHeight", tr("Уровень глаз", "Eye height"), "", () -> p.eyeHeight, v -> p.eyeHeight = v));
            r.add(bool("hitboxes.direction", tr("Направление взгляда", "View direction"), "", () -> p.direction, v -> p.direction = v));
            r.add(disclosure("hitboxes.arrows", tr("Настроить стрелки", "Configure direction lines")));
            section(r, "hitboxes.arrows", extra -> {
                extra.add(bool("hitboxes.directionPlayers", tr("Стрелки игроков", "Player direction lines"), "", () -> p.directionPlayers, v -> p.directionPlayers = v));
                extra.add(bool("hitboxes.directionMobs", tr("Стрелки мобов", "Mob direction lines"), "", () -> p.directionMobs, v -> p.directionMobs = v));
                extra.add(bool("hitboxes.directionItems", tr("Стрелки предметов", "Item direction lines"), "", () -> p.directionItems, v -> p.directionItems = v));
                extra.add(bool("hitboxes.directionProjectiles", tr("Стрелки снарядов", "Projectile direction lines"), "", () -> p.directionProjectiles, v -> p.directionProjectiles = v));
                extra.add(bool("hitboxes.directionOthers", tr("Стрелки прочих сущностей", "Other entity direction lines"), "", () -> p.directionOthers, v -> p.directionOthers = v));
                extra.add(slider("hitboxes.directionLength", tr("Длина стрелок", "Direction line length"), "", () -> p.directionLength, v -> p.directionLength = v, .1, 4, .1, " m"));
            });
            r.add(slider("hitboxes.distance", tr("Дальность", "Distance"), "", () -> p.distance, v -> p.distance = v, 4, 64, 1, " m"));
            r.add(effectColor("hitboxes.color", tr("Цвет контуров", "Box color"), () -> p.color, v -> p.color = v));
            r.add(effectColor("hitboxes.eyeColor", tr("Цвет уровня глаз", "Eye level color"), () -> p.eyeColor, v -> p.eyeColor = v));
            r.add(effectColor("hitboxes.directionColor", tr("Цвет стрелок", "Direction line color"), () -> p.directionColor, v -> p.directionColor = v));
            return r;
        }
        if (m == Module.OTHER_TIERS) {
            List<Row> r = new ArrayList<>(); var p = cfg().otherTiers;
            r.add(info(ru.bloodhelper.client.tiers.TierService.status(ru()), ru.bloodhelper.client.tiers.TierService.selfStatus(ru())));
            r.add(info(tr("/checktiers <ник> — все киты игрока", "/checktiers <name> — all player kits"), tr("Отдельное окно с выбором тир-листа", "A separate viewer with a provider picker")));
            r.add(choice("otherTiers.provider", tr("Тир-лист", "Tier list"), "", () -> p.provider, v -> p.provider = v,
                    new String[]{"CIS","MC","PVP","A","MY"}, new String[]{"CIS Tiers","MCTiers","PvPTiers","ATiers","MyTiers"}));
            r.add(choice("otherTiers.gamemode", tr("Режим", "Gamemode"), "", () -> p.gamemode, v -> p.gamemode = v,
                    new String[]{"BEST","sword","axe","uhc","pot","nethpot","smp","vanilla","mace","spear","netherop","diaop","dsmp","suhc","creeper","smace","spearmace"},
                    new String[]{tr("Лучший тир", "Best tier"),"Sword","Axe","UHC","Pot","Nether Pot","SMP","Crystal","Mace","Spear","Nether OP","Diamond OP","Diamond SMP","Shield UHC","Creeper","Shield Mace","Spear Mace"}));
            r.add(choice("otherTiers.position", tr("Положение тира", "Tier position"),
                    tr("Слева или справа от ника", "Before or after the player name"), () -> p.position, v -> p.position = v,
                    new String[]{"LEFT", "RIGHT"}, new String[]{tr("Слева", "Left"), tr("Справа", "Right")}));
            r.add(bool("otherTiers.nametags", tr("Возле ников", "Nametags"), "", () -> p.nametags, v -> p.nametags = v));
            r.add(bool("otherTiers.tab", tr("В списке Tab", "Tab list"), "", () -> p.tab, v -> p.tab = v));
            r.add(bool("otherTiers.icons", tr("Иконки сайта", "Website icons"), "", () -> p.icons, v -> p.icons = v));
            r.add(info(tr("CIS скачивает общий список; остальные сайты получают ники.", "CIS downloads a snapshot; other sites receive player names."),
                    tr("Результаты кэшируются. Нет данных — тир не рисуется.", "Results are cached. Missing ratings are not displayed.")));
            return r;
        }
        if (m == Module.AI_ASSISTANT) {
            List<Row> r = new ArrayList<>();
            r.add(info(tr("Qwen2.5 0.5B · локально · CPU", "Qwen2.5 0.5B · local · CPU"),
                    tr("Панель справа от меню. Скачивание по кнопке.", "Panel beside the menu. Download on request.")));
            r.add(slider("aiAssistant.threads", tr("Потоков CPU", "CPU threads"),
                    tr("Меньше потоков — меньше конкуренции с игрой", "Fewer threads leave more CPU time for the game"),
                    () -> cfg().aiAssistant.threads, v -> { cfg().aiAssistant.threads=(int)v; ru.bloodhelper.client.assistant.AssistantService.get().closePanel(); }, 1, 2, 1, ""));
            r.add(info(tr("В памяти, пока модуль включён", "Resident while the module is enabled"),
                    tr("Отвечает по справке, не меняет настройки", "Answers from help; does not change settings")));
            return r;
        }
        if (m == Module.ASPECT_RATIO) {
            var p = cfg().aspectRatio; List<Row> r = new ArrayList<>();
            r.add(choice("aspectRatio.preset",tr("Соотношение сторон", "Aspect ratio"),tr("Мир растягивается, HUD сохраняет форму", "The world stretches; HUD keeps its shape"),()->p.preset,v->p.preset=v,
                    new String[]{"NATIVE","4:3","5:4","16:9","16:10","21:9","CUSTOM"},
                    new String[]{tr("Родное", "Native"),"4:3","5:4","16:9","16:10","21:9",tr("Своё", "Custom")}));
            if ("CUSTOM".equals(p.preset) || indexingSettings) {
                r.add(slider("aspectRatio.width",tr("Ширина", "Width"),tr("Часть соотношения, не пиксели", "Ratio units, not pixels"),()->p.customWidth,v->p.customWidth=v,1,64,.1,""));
                r.add(slider("aspectRatio.height",tr("Высота", "Height"),"",()->p.customHeight,v->p.customHeight=v,1,64,.1,""));
                r.add(info(tr("Диапазон: 1:4 — 4:1", "Range: 1:4 — 4:1"),tr("Крайние значения ограничиваются", "Extreme ratios are clamped")));
            }
            return r;
        }
        if (m == Module.MOTION_BLUR) {
            var p = cfg().motionBlur; List<Row> r = new ArrayList<>();
            r.add(slider("motionBlur.strength",tr("Сила", "Strength"),tr("Интенсивность следа движения", "Motion trail intensity"),()->p.strength*100,v->p.strength=v/100,0,90,1,"%"));
            r.add(slider("motionBlur.duration",tr("Длительность следа", "Trail duration"),"",()->p.durationMs,v->p.durationMs=(int)v,20,250,5,tr(" мс", " ms")));
            r.add(bool("motionBlur.zoom",tr("Во время приближения", "During zoom"),tr("Размытие при использовании Zoom", "Blur while using Zoom"),()->p.duringZoom,v->p.duringZoom=v));
            return r;
        }
        if (!indexingSettings && !cfg().serverAllowsModule(m.id)) return List.of(info(
                ru.bloodhelper.client.policy.RemoteModulePolicy.restrictionReason(m.id, ru()),
                ru.bloodhelper.client.policy.RemoteModulePolicy.status(ru())));
        if (m == Module.CHAT_TOOLS) {
            List<Row> r = new ArrayList<>();
            featureSection(r, "chat.history", tr("История и поиск", "History and search"), Module.CHAT_TOOLS);
            r.add(disclosure("chat.mentions", tr("Упоминания", "Mentions")));
            section(r, "chat.mentions", extra -> {
                var p = cfg().chatMentions;
                extra.add(featureToggle(Module.CHAT_MENTIONS, tr("Распознавать упоминания", "Detect mentions")));
                extra.add(bool("chatMentions.highlight", tr("Подсветка ника", "Highlight name"),
                        tr("Выделять обращение в чате", "Highlight mentions in chat"), () -> p.highlight, v -> p.highlight = v));
                extra.add(new Row(42, (g,x,y,w) -> button(g,"chat.mentionAlerts",x+18,y+3,w-36,29,
                        tr("Настроить сигналы", "Configure alerts"), () -> {
                            search.setValue(tr("уведомления", "notifications")); scroll=0;
                            expanded.add(Module.NOTIFICATIONS); advanced.add("notifications.mentions");
                            closeDropdown(); focus(null);
                        })));
            });
            featureSection(r, "chat.drafts", tr("Черновики", "Drafts"), Module.CHAT_DRAFTS);
            featureSection(r, "chat.coordinates", tr("Координаты из чата", "Chat coordinates"), Module.COORDINATE_LINKS);
            return r;
        }
        if (m == Module.NOTIFICATIONS) {
            List<Row> r = new ArrayList<>(); var p = cfg().notifications;
            featureSection(r, "notifications.warnings", tr("Броня, запас и эффекты", "Armor, stock and effects"), Module.NOTIFICATIONS);
            featureSection(r, "notifications.ready", tr("Готовность способностей", "Ability readiness"), Module.COOLDOWN_READY);
            featureSection(r, "notifications.mentions", tr("Упоминания в чате", "Chat mentions"), Module.CHAT_MENTIONS);
            featureSection(r, "notifications.desktop", tr("Когда игра свёрнута", "While the game is unfocused"), Module.BACKGROUND_ALERTS);
            r.add(disclosure("notifications.presentation", tr("Вид и расположение", "Appearance and placement")));
            section(r, "notifications.presentation", extra -> {
                extra.add(info(tr("Важные предупреждения показываются первыми.", "Important warnings appear first."),
                        tr("Одновременные окончания эффектов объединяются.", "Effects ending together share one card.")));
                extra.add(slider("notifications.durationSeconds", tr("Длительность", "Duration"), tr("Время показа всех плашек", "Display time for every card"), () -> p.durationSeconds, v -> p.durationSeconds = (int)v,2,10,1,tr(" с", " s")));
                extra.add(slider("notifications.maxVisible", tr("Уведомлений", "Visible notices"), tr("Всего на экране", "Total cards on screen"), () -> p.maxVisible, v -> p.maxVisible = (int)v,1,4,1,""));
                extra.add(new Row(42,(g,x,y,w)->button(g,"notifications.history",x+18,y+3,w-36,29,tr("История и тихий режим","History and snooze")+" · "+ru.bloodhelper.client.hud.NotificationInbox.unread(),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.NotificationHistoryScreen(this)))));
                extra.add(new Row(42,(g,x,y,w)->button(g,"notifications.sounds",x+18,y+3,w-36,29,tr("Звуки событий", "Event sounds"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.NotificationSoundSettingsScreen(this)))));
                extra.add(new Row(42, (g,x,y,w) -> button(g,"notifications.test",x+18,y+3,w-36,29,tr("Пробное уведомление", "Test notification"),this::testNotification)));
                widgetSettings(extra, "notifications", p);
            });
            return r;
        }
        return moduleRows(m);
    }
    private void titleSetting(List<Row> rows, String id) {
        rows.add(bool(id + ".showTitle", tr("Показывать название", "Show widget title"),
                tr("Скрыть заголовок, оставив показатели", "Hide the title while keeping values"),
                () -> !Boolean.FALSE.equals(cfg().hudTitles.get(id)), v -> cfg().setHudTitle(id, v)));
    }
    private List<Row> moduleRows(Module m) {
        List<Row> r = new ArrayList<>();
        switch (m) {
        
        
        
        
        case HOTBAR_MARKERS -> r.add(new Row(42,(g,x,y,w)->button(g,"hotbarMarkers.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.HOTBAR)))));
        case HOTBAR_KEYS -> r.add(new Row(42,(g,x,y,w)->button(g,"hotbarKeys.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.HOTBAR)))));
        case TOTEM_ANIMATION -> r.add(new Row(42,(g,x,y,w)->button(g,"totemAnimation.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.TOTEM)))));
        case SCOREBOARD_CONTROL -> r.add(new Row(42,(g,x,y,w)->button(g,"scoreboardControl.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.SCOREBOARD)))));
        case HEALTH_DISPLAY -> r.add(new Row(42,(g,x,y,w)->button(g,"healthDisplay.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.HEALTH)))));
        case TITLES_CONTROL -> r.add(new Row(42,(g,x,y,w)->button(g,"titlesControl.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.TITLES)))));
        case ACTIONBAR_CONTROL -> r.add(new Row(42,(g,x,y,w)->button(g,"actionbarControl.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HudItemControlsScreen(this,ru.bloodhelper.client.modules.HudItemControlsScreen.Page.ACTIONBAR)))));
        case CHAT_CALCULATOR -> r.add(info(tr("Начни строку с =: + − * / % ^ и скобки.", "Start with =: + − * / % ^ and parentheses."),tr("Enter — копировать, Tab — вставить результат.", "Enter copies; Tab inserts the result.")));
        case TIME_CHANGER -> r.add(new Row(42,(g,x,y,w)->button(g,"timeChanger.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.WorldVisualSettingsScreen(this, ru.bloodhelper.client.modules.WorldVisualSettingsScreen.Section.TIME)))));
        case WEATHER_CHANGER -> r.add(new Row(42,(g,x,y,w)->button(g,"weatherChanger.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.WorldVisualSettingsScreen(this, ru.bloodhelper.client.modules.WorldVisualSettingsScreen.Section.WEATHER)))));
        case FULL_BRIGHT -> r.add(new Row(42,(g,x,y,w)->button(g,"fullBright.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.WorldVisualSettingsScreen(this, ru.bloodhelper.client.modules.WorldVisualSettingsScreen.Section.FULLBRIGHT)))));
        case AMBIENCE -> r.add(new Row(42,(g,x,y,w)->button(g,"ambience.settings",x+18,y+3,w-36,29,tr("Настроить", "Settings"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.WorldVisualSettingsScreen(this, ru.bloodhelper.client.modules.WorldVisualSettingsScreen.Section.AMBIENCE)))));
        
        case BETTER_NAME_VISIBILITY -> {
            var p = cfg().betterNameVisibility;
            r.add(info(tr("Более заметные ники, в том числе за блоками", "Clearer names, including behind blocks"),
                    tr("Hoetty · Better Name Visibility · MIT", "Hoetty · Better Name Visibility · MIT")));
            r.add(effectColor("betterNameVisibility.textColor",tr("Цвет ника","Name color"),()->p.textColor,v->p.textColor=v));
            r.add(slider("betterNameVisibility.textOpacity",tr("Непрозрачность ника","Name opacity"),"",()->p.textOpacity,v->p.textOpacity=(int)v,10,100,1,"%"));
            r.add(effectColor("betterNameVisibility.backgroundColor",tr("Цвет фона ника","Name background color"),()->p.backgroundColor,v->p.backgroundColor=v));
            r.add(slider("betterNameVisibility.backgroundOpacity",tr("Непрозрачность фона","Background opacity"),"",()->p.backgroundOpacity,v->p.backgroundOpacity=(int)v,0,100,1,"%"));
            r.add(bool("betterNameVisibility.fullbright",tr("Яркие ники в темноте","Fullbright names"),"",()->p.fullbright,v->p.fullbright=v));
            r.add(slider("betterNameVisibility.distantScale",tr("Масштабирование вдали","Distant name scaling"),
                    tr("0 — обычный размер, 100 — постоянный на экране","0: normal size; 100: constant screen size"),()->p.distantScale*100,v->p.distantScale=v/100,0,100,1,"%"));
            r.add(bool("betterNameVisibility.unlimitedDistance",tr("Дальше 64 блоков","Beyond 64 blocks"),
                    tr("Только для уже загруженных сущностей","Only for entities already loaded"),()->p.unlimitedDistance,v->p.unlimitedDistance=v));
            r.add(bool("betterNameVisibility.disableTeamColors",tr("Единый цвет ников","Uniform name color"),
                    tr("Не использовать цвета команд","Override team colors"),()->p.disableTeamColors,v->p.disableTeamColors=v));
        }
        case OPTIMIZER -> {
            var p = cfg().optimizer;
            r.add(bool("optimizer.droppedItems", tr("Убирать выбранные предметы на полу", "Hide selected dropped items"),
                    tr("Выбор предметов и отдельных зелий", "Choose items and individual potions"),
                    () -> p.droppedItems.enabled, v -> p.droppedItems.enabled = v));
            r.add(new Row(42, (g,x,y,w) -> button(g,"optimizer.chooseDroppedItems",x+18,y+3,w-36,29,
                    tr("Выбрать предметы · поиск", "Choose items · search"),
                    () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.DroppedItemFilterScreen(this)))));
            r.add(bool("optimizer.signs", tr("Оптимизация табличек", "Sign optimization"),
                    tr("Меньше дальних моделей и текста", "Fewer distant models and text"), () -> p.signs, v -> p.signs = v));
            r.add(slider("optimizer.signDistance", tr("Дальность табличек", "Sign distance"),
                    tr("Обычные и подвесные таблички", "Standing, wall and hanging signs"), () -> p.signDistance,
                    v -> { p.signDistance = (int)v; p.sanitize(); }, 16, 64, 4, tr(" м", " m")));
            r.add(slider("optimizer.signTextDistance", tr("Дальность текста", "Sign text distance"), "",
                    () -> p.signTextDistance, v -> { p.signTextDistance = (int)v; p.sanitize(); }, 8, 64, 4, tr(" м", " m")));
            r.add(bool("optimizer.hideGrass", tr("Скрыть траву и папоротники", "Hide grass and ferns"),
                    tr("Только видимость; блоки остаются", "Visual only; blocks remain"), () -> p.hideGrass, v -> p.hideGrass = v));
            r.add(bool("optimizer.disableEntityShadows", tr("Убрать тени существ", "Disable entity shadows"),
                    tr("Без круглых теней под игроками и мобами", "Skip round shadows under players and mobs"),
                    () -> p.disableEntityShadows, v -> p.disableEntityShadows = v));
            r.add(bool("optimizer.decorativeParticles", tr("Убрать фоновые частицы", "Skip ambient particles"),
                    tr("Листья, споры и пепел", "Leaves, spores and ash"), () -> p.decorativeParticles, v -> p.decorativeParticles = v));
            r.add(info(tr("Взрывы и боевые эффекты остаются", "Explosions and combat effects remain"),
                    tr("Смена травы обновляет геометрию чанков", "Changing grass rebuilds chunk geometry")));
        }
        case BLOODSTONE_CIRCLES -> {
            var p=cfg().bloodstoneCircles;
            r.add(bool("circles.tab",tr("В табе","In tab"),"",()->p.tab,v->p.tab=v));
            r.add(bool("circles.names",tr("Над головами","Above players"),"",()->p.nameplates,v->p.nameplates=v));
            r.add(info(tr("Цвет берётся из загруженного ресурспака","Colors come from the loaded resource pack"),"Bloodstone Circles · TukisgDev / Yz1kk"));
        }
        case LOGIN_GUARD -> {
            r.add(info(tr("Пароль скрыт целиком", "Password completely hidden"), tr("/l, /login, /reg, /register и смена пароля", "/l, /login, /reg, /register and password changes")));
            r.add(info(tr("Ввод и отправка работают как обычно", "Typing and sending work normally"), tr("Скрывается только отображение пароля", "Only the visible password is hidden")));
        }
        case HEADS -> {
            r.add(bool("heads.chat", tr("Головы в чате", "Chat heads"), tr("Пропускается, если установлен Chat Heads или голова уже есть", "Skipped when Chat Heads is installed or a head already exists"), () -> cfg().heads.chat, v -> cfg().heads.chat = v));
            r.add(bool("heads.tab", tr("Головы в табе", "Tab heads"), tr("Использует штатное место головы, без второй иконки", "Uses the native head slot without a second icon"), () -> cfg().heads.tab, v -> cfg().heads.tab = v));
            r.add(info(tr("Совместимость", "Compatibility"), ru.bloodhelper.client.modules.HeadsModule.externalChatHeads() ? tr("Chat Heads установлен: головы в чате добавляет он.", "Chat Heads is installed and supplies chat heads.") : tr("Уже существующие головы не дублируются.", "Existing heads are not duplicated.")));
        }
        case SKINS -> {
            var p = cfg().skins;
            r.add(choice("skins.character", tr("Персонаж", "Character"), tr("Высота подогнана под игрока", "Fitted to player height"),
                    () -> p.character, v -> p.character = v,
                    ru.bloodhelper.client.skins.CustomModels.ids(),
                    ru.bloodhelper.client.skins.CustomModels.names("ru".equals(cfg().language))));
            r.add(new Row(150, (g,x,y,w) -> {
                if (ru.bloodhelper.client.skins.CustomModels.validId(p.character)) {
                    CustomFont.regular().draw(g,tr("Своя модель · Просмотр через F5","Custom model · Preview with F5"),x+10,y+60,10,0xFFE0E0E0);
                    return;
                }
                texture(g, "skins/" + p.character.toLowerCase(java.util.Locale.ROOT), x + (w - 144) / 2, y + 2, 144, 144, 384, 384, 0xFFFFFFFF);
            }));
            r.add(new Row(42,(g,x,y,w)->button(g,"skins.localImport",x+18,y+3,w-36,29,tr("Выбрать .bbmodel с компьютера","Choose local .bbmodel"),ru.bloodhelper.client.skins.CustomModels::choose)));
            r.add(info(tr("Своя модель видна только тебе", "Your local model is only visible to you"), tr("Файл остаётся на компьютере и не отправляется на сервер", "The file stays on your computer and is never uploaded")));
            r.add(info(tr("Загрузка модели", "Model import"), ru.bloodhelper.client.skins.CustomModels.notice()));

            r.add(bool("skins.heldItems", tr("Предметы у Руди в F5", "Rudy held items in third person"), "", () -> p.heldItems, v -> p.heldItems = v));
            r.add(info(tr("F5 — посмотреть персонажа", "Press F5 to see your character"), tr("От первого лица — обычные руки и предметы", "First-person hands and items stay unchanged")));
            r.add(bool("skins.share",tr("Показывать мой костюм другим","Share my costume"),tr("Другим игрокам с BloodHelper","Other BloodHelper players can see your selection"),()->p.share,v->p.share=v));
            r.add(bool("skins.showOthers",tr("Видеть костюмы других","Show other players' costumes"),tr("Можно отключить независимо от своего костюма","Independent of your own costume"),()->p.showOthers,v->p.showOthers=v));
            r.add(info(tr("Верити: перекаты, прыжки и реакция на удары", "Verity: rolling, jumping and hit reactions"), tr("Не меняет хитбокс, движение и урон", "Does not change hitboxes, movement or damage")));
        }
        case INVENTORY_PROFILES -> {
            r.add(info(tr("Меню и кнопку можно двигать за края", "Drag the menu and button by their edges"), tr("Положение сохраняется", "Positions are saved")));
            r.add(info(tr("Открой инвентарь → Раскладки", "Open inventory → Layouts"), tr("До 32 профилей с собственными названиями", "Up to 32 named profiles")));
            r.add(info(tr("ЛКМ — разложить · ПКМ — предпросмотр", "Left click to apply · Right click to preview"), tr("Сохрани текущие слоты под своим названием", "Save current slots under a name")));
            r.add(info(tr("Защищённые слоты сохраняются", "Locked slots stay in place"), tr("Перемещает имеющиеся стаки; закрытие инвентаря останавливает", "Moves existing stacks; closing inventory stops the operation")));
        }
        case INVENTORY_SEARCH -> r.add(info(tr("Ctrl+F — найти предмет", "Ctrl+F — find items"), tr("Esc — очистить поиск, ещё раз — скрыть", "Esc clears the query, again hides search")));
        
        
        
        
        case COMMAND_LAYOUT -> {
            r.add(info(tr("/ызфцт → /spawn, /рудз → /help", "/ызфцт → /spawn, /рудз → /help"), tr("Исправляется только название команды.", "Only the command name is corrected.")));
            r.add(info(tr("Ники, причины и сообщения сохраняются.", "Names, reasons and messages are preserved."), tr("Точка вместо / сработает для известных команд.", "A dot in place of / works for known commands.")));
        }
        case SCREENSHOT_ACTIONS -> {
            r.add(info(tr("После F2 в чате: Скопировать, обрезка, замазка и стрелка.", "After F2: Copy, crop, redact and arrow actions in chat."),
                    tr("Снимок попадает в буфер только по кнопке.", "Copy sends the image directly to the clipboard.")));
        }
        case CPS -> { var p=cfg().cps; r.add(choice("cps.style",tr("Стиль", "Style"),"",()->p.style,v->p.style=v,new String[]{"BLOODHELPER","SIMPLE"},new String[]{"BloodHelper",tr("Простой", "Simple")})); r.add(bool("cps.left","ЛКМ / LMB","",()->p.left,v->p.left=v)); r.add(bool("cps.right","ПКМ / RMB","",()->p.right,v->p.right=v)); r.add(bool("cps.middle","СКМ / MMB","",()->p.middle,v->p.middle=v)); widgetSettings(r,"cps",p); }
        case WATERMARK -> {
            var p = cfg().watermark;
            titleSetting(r, "watermark");
            r.add(choice("watermark.layout", tr("Вид", "Layout"), tr("Каждый раздельный показатель можно двигать в редакторе HUD", "Drag every separate metric independently in the HUD editor"),
                    () -> p.layout, v -> p.layout = v, new String[]{"GROUPED","SEPARATE"},
                    new String[]{tr("Один островок", "One island"),tr("Раздельные", "Separate")}));
            r.add(new Row(64, (g,x,y,w) -> {
                label(g,tr("Надпись", "Text"),x+18,y+6,11,MUTED);
                if (focused != watermarkText && !watermarkText.getValue().equals(p.text)) watermarkText.setValue(p.text);
                field(g,watermarkText,x+18,y+28,w-36,"watermark.text");
            }));
            r.add(bool("watermark.fps", "FPS", tr("Кадры в секунду", "Frames per second"), () -> p.showFps, v -> p.showFps = v));
            r.add(bool("watermark.ping", tr("Пинг", "Ping"), tr("Задержка до сервера", "Server latency"), () -> p.showPing, v -> p.showPing = v));
            r.add(bool("watermark.server", tr("Адрес сервера", "Server address"), tr("Сервер, на котором играешь", "The server you are playing on"), () -> p.showServer, v -> p.showServer = v));
            r.add(bool("watermark.coordinates", tr("Координаты X Y Z", "Coordinates X Y Z"), tr("Текущая позиция в блоках", "Current block position"), () -> p.showCoordinates, v -> p.showCoordinates = v));
            r.add(bool("watermark.clock", tr("Часы", "Clock"), tr("Местное время, часы, минуты и секунды", "Local time, hours, minutes and seconds"), () -> p.showClock, v -> p.showClock = v));
            r.add(bool("watermark.session", tr("Длительность сессии", "Session duration"), tr("Время с подключения", "Time since joining"), () -> p.showSession, v -> p.showSession = v));
            r.add(bool("watermark.online", tr("Игроки онлайн", "Players online"), tr("Игроки в списке Tab", "Players in the tab list"), () -> p.showOnline, v -> p.showOnline = v));
            r.add(bool("watermark.background", tr("Фон островков", "Island background"), tr("Фон в выбранном стиле", "Background in the selected style"), () -> p.background, v -> p.background = v));
            r.add(bool("watermark.shadow", tr("Тень текста", "Text shadow"), tr("Тень за надписью", "Shadow behind text"), () -> p.shadow, v -> p.shadow = v));
            r.add(choice("watermark.align", tr("Выравнивание", "Alignment"), tr("Привязка по горизонтали", "Horizontal anchor"), () -> p.alignment, v -> p.alignment = v,
                    new String[]{"LEFT","CENTER","RIGHT"}, new String[]{tr("Слева", "Left"),tr("По центру", "Center"),tr("Справа", "Right")}));
            r.add(bool("watermark.bottom", tr("От нижнего края", "Bottom anchor"), tr("Отступ от нижнего края", "Distance from the bottom edge"), () -> p.bottom, v -> p.bottom = v));
            if("SEPARATE".equals(p.layout))r.add(new Row(42,(g,x,y,w)->button(g,"watermark.editor",x+18,y+3,w-36,29,tr("Расставить показатели HUD","Arrange HUD metrics"),()->BloodHelperClient.openHudEditor(this))));
            else positions(r,"watermark",p.position,true);
        }
        case DISCORD_PRESENCE -> {
            var p = cfg().discordPresence;
            r.add(info(DiscordPresenceModule.statusText()));
            r.add(new Row(42, (g,x,y,w) -> button(g,"discordPresence.setup",x+18,y+3,w-36,29,
                    tr("Свой текст", "Custom text"),
                    () -> minecraft.gui.setScreen(new DiscordPresenceScreen(this)))));
            r.add(bool("discordPresence.serverIcon", tr("Иконка сервера", "Server icon"),
                    tr("Значок сервера в углу головы, в том числе со своим текстом", "Server badge over the player head, including custom text"), () -> p.showServerIcon, v -> p.showServerIcon = v));
            r.add(bool("discordPresence.nickname", tr("Показывать ник", "Show nickname"),
                    tr("Ник будет виден в Discord", "Your name will be visible in Discord"), () -> p.showNickname, v -> p.showNickname = v));
            r.add(choice("discordPresence.mode", tr("Активность", "Activity"),
                    tr("Публичная строка статуса", "Public status text"), () -> p.activityMode, v -> p.activityMode = v,
                    new String[]{"SERVER", "CUSTOM"}, new String[]{tr("Адрес сервера", "Server address"), tr("Свой текст", "Custom text")}));
            r.add(bool("discordPresence.elapsed", tr("Время игры", "Session time"),
                    tr("Время с подключения к текущему миру", "Time since joining the current world"), () -> p.showElapsed, v -> p.showElapsed = v));
            r.add(bool("discordPresence.track", tr("Слушает: название трека", "Listening: song title"),
                    tr("Только текущий играющий трек", "Only the currently playing song"), () -> p.showTrack, v -> p.showTrack = v));
            r.add(info(tr("Данные будут видны в профиле Discord.", "Data becomes visible on your Discord profile."),
                    tr("Streamer Mode полностью скрывает статус.", "Streamer Mode hides the entire presence."),
                    tr("BloodHelper · откройте Discord на компьютере.", "BloodHelper · open desktop Discord.")));
        }
        case SHULKER_PREVIEW -> {
            var p = cfg().shulkerPreview;
            r.add(slider("shulkerPreview.scale", tr("Размер", "Size"), tr("Масштаб содержимого", "Contents scale"),
                    () -> p.scale, v -> p.scale = v, .5, 2, .05, "×"));
            r.add(info(tr("Наведи курсор на шалкер в инвентаре.", "Hover a shulker in your inventory.")));
        }
        case CHAT_DRAFTS -> {
            r.add(info(tr("Закрой чат и продолжи при следующем открытии.", "Close chat and continue when you reopen it."),
                    tr("Черновик хранится до выхода с сервера.", "The draft lasts until you disconnect.")));
        }
        case COORDINATE_LINKS -> {
            r.add(info(tr("Нажми на координаты в новом сообщении.", "Click coordinates in a new message."),
                    tr("Проверь имя и измерение перед сохранением.", "Check the name and dimension before saving.")));
            r.add(new Row(42, (g,x,y,w) -> button(g,"coordinateLinks.waypoints",x+18,y+3,w-36,29,
                    tr("Управление метками", "Manage waypoints"), () -> WaypointsModule.openScreen(this))));
        }
        case BACKGROUND_ALERTS -> {
            var p = cfg().backgroundAlerts;
            r.add(bool("backgroundAlerts.mentions", tr("Упоминание в чате", "Chat mention"),
                    tr("Когда обращаются по твоему нику", "When someone mentions your name"), () -> p.mentions, v -> p.mentions = v));
            r.add(bool("backgroundAlerts.combat", tr("Начало PvP", "Combat starts"),
                    tr("По таймеру сервера", "From the server combat timer"), () -> p.combat, v -> p.combat = v));
            r.add(bool("backgroundAlerts.disconnect", tr("Отключение от сервера", "Disconnected"),
                    tr("При потере соединения", "When the connection is lost"), () -> p.disconnect, v -> p.disconnect = v));
            r.add(bool("backgroundAlerts.sound", tr("Звук Windows", "Windows sound"),
                    tr("Звук вместе с уведомлением", "Play a sound with the notification"), () -> p.sound, v -> p.sound = v));
            r.add(slider("backgroundAlerts.cooldown", tr("Пауза между повторами", "Repeat interval"),
                    tr("Для одинаковых уведомлений", "For the same alert type"), () -> p.cooldownSeconds,
                    v -> p.cooldownSeconds = (int)v, 3, 60, 1, tr(" с", " s")));
            r.add(info(tr("Только когда окно игры не в фокусе.", "Only while the game window is unfocused.")));
            String delivery = ru.bloodhelper.client.modules.BackgroundAlerts.status();
            if ("unsupported".equals(delivery)) r.add(info(tr("Уведомления доступны на Windows.", "Desktop notifications require Windows.")));
            else if ("unavailable".equals(delivery)) r.add(info(tr("Windows не приняла уведомление.", "Windows could not accept the notification.")));
        }
        case SLOT_LOCKS -> {
            r.add(bool("slotLocks.hint",tr("Показывать подсказку", "Show hint"),tr("Отдельно от блокировки слотов", "Independent from slot protection"),()->cfg().slotLocks.showHint,v->cfg().slotLocks.showHint=v));
            r.add(new Row(42,(g,x,y,w)->button(g,"slotLocks.resetHint",x+18,y+3,w-36,29,tr("Вернуть подсказку на место", "Reset hint position"),()->{cfg().inventoryUi.slotLocks=new ru.bloodhelper.client.config.InventoryUiSettings.Position();save();})));

            r.add(info(tr("Плашку в инвентаре можно двигать за боковые края", "Drag the inventory hint by its side edges"), tr("Положение сохраняется", "Position is saved")));
            r.add(info(tr("Alt + ЛКМ по своему слоту — поставить / снять замок.", "Alt + left click your slot to lock / unlock."),
                    tr("Замок виден в инвентаре и сундуках. Q, Shift, цифры и F защищены.", "Locks appear in inventory and containers. Q, Shift, numbers and F are guarded.")));
            r.add(info(tr("Защищено слотов: ", "Locked slots: ") + cfg().slotLocks.slots.size()));
            r.add(new Row(38, (g,x,y,w) -> button(g,"slotLocks.clear",x+18,y+2,w-36,28,
                    tr("Снять все замки", "Unlock all slots"), () -> { cfg().slotLocks.slots.clear(); save(); })));
        }
        case DROP_GUARD -> {
            r.add(info(tr("Выбрано предметов: ", "Selected items: ") + cfg().dropGuard.protectedItems.size()));
            r.add(new Row(42, (g,x,y,w) -> button(g,"dropGuard.items",x+18,y+3,w-36,29,
                    tr("Защищённые предметы", "Protected items"), () -> DropGuardModule.openEditor(this))));
            r.add(info(tr("Для выбрасывания нажми ещё раз за 2 с.", "Press again within 2s to drop.")));
        }
        case COMBAT_HUD -> {
            var p = cfg().combatHud;
            var leggings = p.blastLeggings;
            r.add(bool("combatHud.blastLeggings", tr("Взрывоустойчивые поножи", "Blast Protection leggings"),
                    tr("Иконка надетых поножей возле прицела", "Worn enchanted leggings beside the crosshair"), () -> leggings.enabled, v -> leggings.enabled = v));
            r.add(bool("combatHud.blastLeggings.combat", tr("Поножи только в бою", "Leggings only in combat"), "", () -> leggings.onlyInCombat, v -> leggings.onlyInCombat = v));
            r.add(bool("combatHud.blastLeggings.level", tr("Уровень взрывоустойчивости", "Blast Protection level"), "", () -> leggings.showLevel, v -> leggings.showLevel = v));
            r.add(slider("combatHud.blastLeggings.scale", tr("Размер иконки поножей", "Leggings icon size"), "", () -> leggings.position.scale, v -> leggings.position.scale = v, .35, 2, .05, "×"));
            r.add(info(tr("Положение: перетащи иконку в редакторе HUD.", "Position: drag the icon in the HUD editor.")));

            r.add(info(tr("PvP — 30 с, с продлением от сервера.", "PvP: 30s, extended by the server.")));
            r.add(bool("pvp.enabled", tr("Показывать таймер", "Show PvP timer"),
                    tr("Отсчёт текущего PvP-режима", "Show the current server combat countdown"), () -> cfg().pvp.enabled, v -> cfg().pvp.enabled = v));
            r.add(bool("combatHud.useCombatLayout", tr("Боевое расположение", "Combat placement"),
                    tr("Переставлять HUD на время боя", "Use separate positions during combat"), () -> p.useCombatLayout, v -> p.useCombatLayout = v));
            pvpSettings(r);
            r.add(bool("combatHud.compactMusic", tr("Компактная музыка", "Compact music"),
                    tr("Уменьшать островок во время боя", "Use a compact island during combat"), () -> p.compactMusic, v -> p.compactMusic = v));
            r.add(new Row(42, (g,x,y,w) -> button(g,"combatHud.editCombat",x+18,y+3,w-36,29,
                    tr("Настроить боевой HUD", "Edit combat HUD"), () -> CombatHudModule.openCombatEditor(this))));
            r.add(new Row(42, (g,x,y,w) -> button(g,"combatHud.editNormal",x+18,y+3,w-36,29,
                    tr("Настроить обычный HUD", "Edit normal HUD"), () -> BloodHelperClient.openHudEditor(this))));
            r.add(new Row(42, (g,x,y,w) -> button(g,"combatHud.reset",x+18,y+3,w-36,29,
                    tr("Сбросить боевую раскладку", "Reset combat layout"), () -> { CombatHudModule.resetCombatLayout(); save(); })));
        }
        case MUSIC_DUCKING -> {
            var p = cfg().musicDucking;
            r.add(slider("musicDucking.reduction", tr("Приглушать на", "Reduce volume by"),
                    tr("Доля от исходной громкости", "Percentage of the original volume"),
                    () -> p.reductionPercent, v -> p.reductionPercent = v, 0, 100, 5, "%"));
            r.add(info(tr("В бою остаётся ", "Combat volume is ") + Math.round(100 - p.reductionPercent)
                    + tr("% от исходной громкости.", "% of the original volume."),
                    tr("После боя громкость плавно возвращается.", "Volume fades back after combat.")));
            r.add(info(tr("Работает и без Dynamic Island.", "Also works without Dynamic Island.")));
        }
        case CHAT_MENTIONS -> {
            var p = cfg().chatMentions;
            r.add(bool("chatMentions.notifications", tr("Уведомление", "Notification"), tr("Плашка при новом упоминании", "Show a card for a new mention"), () -> p.notification, v -> p.notification = v));
            r.add(bool("chatMentions.sound", tr("Звук", "Sound"), tr("Тихий сигнал упоминания", "Play a quiet mention sound"), () -> p.sound, v -> p.sound = v));
            r.add(slider("chatMentions.volume", tr("Громкость сигнала", "Sound volume"), tr("Громкость только этого сигнала", "Volume of this alert only"), () -> p.soundVolume, v -> p.soundVolume = v, 0, .5, .01, "×"));
            r.add(slider("chatMentions.cooldown", tr("Интервал сигналов", "Alert interval"), tr("Защита от частых упоминаний", "Limit frequent mention alerts"), () -> p.cooldownSeconds, v -> p.cooldownSeconds = (int)v, 1, 30, 1, tr(" с", " s")));
        }
        case COOLDOWN_READY -> {
            var p = cfg().cooldownReady;
            r.add(bool("cooldownReady.notify", tr("Уведомление", "Notification"), tr("Плашка готовности способности", "Show a cooldown ready card"), () -> p.notify, v -> p.notify = v));
            r.add(bool("cooldownReady.sound", tr("Звук", "Sound"), tr("Тихий сигнал готовности", "Play a quiet ready sound"), () -> p.sound, v -> p.sound = v));
            r.add(slider("cooldownReady.volume", tr("Громкость сигнала", "Sound volume"), tr("Громкость только этого сигнала", "Volume of this alert only"), () -> p.volume, v -> p.volume = v, 0, 1, .05, "×"));
            r.add(slider("cooldownReady.minimum", tr("Минимальный кулдаун", "Minimum cooldown"), tr("Не сигналить о коротких кулдаунах", "Ignore shorter cooldowns"), () -> p.minimumSeconds, v -> p.minimumSeconds = (int)v, 0, 60, 1, tr(" с", " s")));
            r.add(bool("cooldownReady.selected", tr("Только выбранные", "Selected only"), tr("Фильтр по группе кулдауна", "Filter by cooldown group"), () -> p.onlySelected, v -> p.onlySelected = v));
            r.add(new Row(42, (g,x,y,w) -> button(g,"cooldownReady.groups",x+18,y+3,w-36,29,
                    tr("Выбрать перезарядки", "Choose cooldowns"), () -> CooldownReadyModule.openScreen(this))));
            r.add(info(tr("PvP-таймер не вызывает уведомлений.", "The PvP timer never triggers alerts.")));
        }
        case ZOOM -> {
            var p = cfg().zoom;
            r.add(info(tr("Клавиша: ", "Key: ") + ZoomModule.keyName(),
                    tr("Назначается в управлении Minecraft.", "Set it in Minecraft Controls.")));
            r.add(bool("zoom.toggle", tr("По нажатию", "Toggle mode"), tr("Выключено — удерживать клавишу", "Off: hold the key to zoom"), () -> p.toggle, v -> p.toggle = v));
            r.add(slider("zoom.magnification", tr("Приближение", "Magnification"), tr("По умолчанию 2,5×; дальше колесом", "Defaults to 2.5×; scroll to adjust"), () -> p.magnification, v -> p.magnification = v, 2, 100, .5, "×"));
            r.add(bool("zoom.affectHandFov", tr("Зум предмета в руке", "Zoom held item"), tr("Проекция руки как в Zoomify", "Zoomify hand projection"), () -> p.affectHandFov, v -> p.affectHandFov = v));
            r.add(bool("zoom.relativeViewBobbing", tr("Меньше покачивания", "Relative view bobbing"), tr("Уменьшать покачивание при зуме", "Reduce view bobbing while zooming"), () -> p.relativeViewBobbing, v -> p.relativeViewBobbing = v));
            r.add(bool("zoom.scrollEnabled", tr("Приближение колесом", "Scroll zoom"), tr("Крути колесо во время зума", "Scroll while zooming"), () -> p.scrollEnabled, v -> p.scrollEnabled = v));
            if (p.scrollEnabled) {
                r.add(slider("zoom.scrollStep", tr("Шаг колеса", "Scroll step"), tr("Множитель за один шаг", "Multiplier per scroll step"), () -> p.scrollStep, v -> p.scrollStep = v, 1.05, 2, .05, "×"));
                r.add(bool("zoom.rememberZoom", tr("Запоминать приближение", "Remember zoom"), tr("Сохранять выбранный колесом масштаб", "Keep the zoom level between presses"), () -> p.rememberZoom, v -> p.rememberZoom = v));
            }
            r.add(bool("zoom.relativeSensitivity", tr("Чувствительность по масштабу", "Relative sensitivity"), tr("Снижать чувствительность при приближении", "Reduce sensitivity with zoom level"), () -> p.relativeSensitivity, v -> p.relativeSensitivity = v));
            if (!p.relativeSensitivity) r.add(slider("zoom.sensitivity", tr("Чувствительность", "Sensitivity"), tr("Доля обычной чувствительности", "Multiplier while zoomed in"), () -> p.sensitivity, v -> p.sensitivity = v, .05, 1, .05, "×"));
            r.add(slider("zoom.zoomInSeconds", tr("Время приближения", "Zoom-in duration"), tr("0 — мгновенно", "0 means instant"), () -> p.zoomInSeconds, v -> p.zoomInSeconds = v, 0, 1, .05, tr(" с", " s")));
            r.add(slider("zoom.zoomOutSeconds", tr("Время отдаления", "Zoom-out duration"), tr("0 — мгновенно", "0 means instant"), () -> p.zoomOutSeconds, v -> p.zoomOutSeconds = v, 0, 1, .05, tr(" с", " s")));
        }
        case DEATH_SCREENSHOT -> {
            var p = cfg().deathScreenshot;
            r.add(info(tr("Снимок при каждой смерти.", "A screenshot on each death.")));
            r.add(new Row(42, (g,x,y,w) -> button(g,"deathScreenshot.gallery",x+18,y+3,w-36,29,
                    tr("Открыть галерею", "Open gallery"), () -> DeathScreenshotModule.openGallery(this))));
            r.add(bool("deathScreenshot.notify", tr("Уведомление", "Saved notification"), tr("Сообщать о сохранённом снимке", "Notify when a screenshot is saved"), () -> p.notifySaved, v -> p.notifySaved = v));
            r.add(slider("deathScreenshot.galleryLimit", tr("Снимков в списке", "Gallery size"), tr("Старые файлы не удаляются", "Older files are not deleted"), () -> p.galleryLimit, v -> p.galleryLimit = (int)v, 10, 200, 10, ""));
        }
        case ABILITY_GUIDE -> {
            r.add(info(tr("Способности и твои заметки.", "Abilities and your notes.")));
            r.add(new Row(42, (g,x,y,w) -> button(g,"abilityGuide.open",x+18,y+3,w-36,29,
                    tr("Открыть справочник", "Open ability guide"), () -> AbilityGuideModule.openScreen(this))));
            r.add(info(tr("Клавиша: ", "Key: ") + AbilityGuideModule.keyName(),
                    tr("Назначается в управлении Minecraft.", "Set it in Minecraft Controls.")));
        }
        case QUICK_COMMANDS -> {
            r.add(info(tr("Открыть колесо: ", "Open wheel: ") + QuickCommandsModule.keyName(),
                    tr("ЛКМ — выбрать, Esc — закрыть.", "Left click selects; Esc cancels.")));
            r.add(new Row(42, (g,x,y,w) -> button(g,"quickCommands.configure",x+18,y+3,w-36,29,
                    tr("Настроить четыре пункта", "Configure four slots"), () -> QuickCommandsModule.openEditor(this))));
            r.add(info(tr("GG — сообщение, /spawn — команда.", "GG is chat; /spawn is a command."),
                    tr("Клавиша меняется в управлении Minecraft.", "Change the binding in Minecraft Controls.")));
        }
        case LEGENDARY_VISUALS -> {
            var p=cfg().legendaryVisuals;
            r.add(bool("legendaryVisuals.trails",tr("Следы и зоны способностей","Ability trails and zones"),tr("Видимые рывки, зоны и точки активации","Observed movement, zones and activation points"),()->p.trails,v->{p.trails=v;ru.bloodhelper.client.visuals.LegendaryVisuals.reset();}));
            r.add(bool("legendaryVisuals.loot",tr("Подсветка лута","Loot highlight"),tr("Только выброшенные предметы","Dropped items only"),()->p.loot,v->p.loot=v));
            r.add(slider("legendaryVisuals.distance",tr("Дальность","Distance"),tr("Максимальное расстояние","Maximum distance"),()->p.distance,v->p.distance=v,8,128,4,tr(" м"," m")));
            r.add(slider("legendaryVisuals.scale",tr("Размер подписей","Label size"),tr("Метки в мире","World labels"),()->p.labelScale,v->p.labelScale=v,.6,1.5,.05,"×"));
            r.add(bool("legendaryVisuals.names",tr("Подписи","Labels"),tr("Названия предметов и способностей","Item and ability names"),()->p.names,v->p.names=v));
            r.add(disclosure("legendaryVisuals.abilities",tr("Настройки способностей","Ability settings")));
            section(r,"legendaryVisuals.abilities",extra->{
                extra.add(bool("legendaryVisuals.self",tr("Свои способности","Own abilities"),"",()->p.self,v->{p.self=v;ru.bloodhelper.client.visuals.LegendaryVisuals.reset();}));
                extra.add(bool("legendaryVisuals.others",tr("Способности других","Other players' abilities"),"",()->p.others,v->{p.others=v;ru.bloodhelper.client.visuals.LegendaryVisuals.reset();}));
                extra.add(bool("legendaryVisuals.katana",tr("Катана Дракона","Dragon Katana"),"",()->p.katana,v->p.katana=v));
                extra.add(effectColor("legendaryVisuals.katanaColor",tr("Цвет: Катана Дракона","Color: Dragon Katana"),()->p.katanaColor,v->p.katanaColor=v));
                extra.add(bool("legendaryVisuals.mace",tr("Лёгкая Булава","Light Mace"),"",()->p.mace,v->p.mace=v));
                extra.add(effectColor("legendaryVisuals.maceColor",tr("Цвет: Лёгкая Булава","Color: Light Mace"),()->p.maceColor,v->p.maceColor=v));
                extra.add(bool("legendaryVisuals.staff",tr("Посох Жителя","Villager Staff"),"",()->p.staff,v->p.staff=v));
                extra.add(effectColor("legendaryVisuals.staffColor",tr("Цвет: Посох Жителя","Color: Villager Staff"),()->p.staffColor,v->p.staffColor=v));
                extra.add(bool("legendaryVisuals.sculk",tr("Скалковый Арбалет","Sculk Crossbow"),"",()->p.sculk,v->p.sculk=v));
                extra.add(effectColor("legendaryVisuals.sculkColor",tr("Цвет: Скалковый Арбалет","Color: Sculk Crossbow"),()->p.sculkColor,v->p.sculkColor=v));
                extra.add(bool("legendaryVisuals.orbital",tr("Орбитальная пушка: Стабшот","Orbital Cannon: Stabshot"),tr("ПКМ без Shift; подтверждение по кулдауну","Right click without Shift; cooldown confirmation"),()->p.orbital,v->p.orbital=v));
                extra.add(bool("legendaryVisuals.orbitalPreview",tr("Зона при прицеливании","Aiming preview"),"",()->p.orbitalPreview,v->p.orbitalPreview=v));
                extra.add(slider("legendaryVisuals.orbitalRadius",tr("Радиус Стабшота","Stabshot radius"),tr("Оценка зоны; зависит от настроек сервера и укрытий","Estimated area; server settings and cover affect damage"),()->p.orbitalRadius,v->p.orbitalRadius=v,1,24,.5,tr(" м"," m")));
                extra.add(slider("legendaryVisuals.orbitalSeconds",tr("Зона после выстрела","Post-shot marker duration"),"",()->p.orbitalSeconds,v->p.orbitalSeconds=v,.5,10,.5,tr(" с"," s")));
                extra.add(effectColor("legendaryVisuals.orbitalColor",tr("Цвет: Стабшот","Color: Stabshot"),()->p.orbitalColor,v->p.orbitalColor=v));
                extra.add(bool("legendaryVisuals.shadow",tr("Теневой клинок","Shadow Blade"),"",()->p.shadow,v->p.shadow=v));
                extra.add(effectColor("legendaryVisuals.shadowColor",tr("Цвет: Теневой клинок","Color: Shadow Blade"),()->p.shadowColor,v->p.shadowColor=v));
                extra.add(bool("legendaryVisuals.timeBow",tr("Лук времени","Time Bow"),"",()->p.timeBow,v->p.timeBow=v));
                extra.add(effectColor("legendaryVisuals.timeBowColor",tr("Цвет: Лук времени","Color: Time Bow"),()->p.timeBowColor,v->p.timeBowColor=v));
                extra.add(slider("legendaryVisuals.trailSeconds",tr("Длительность следов","Trail duration"),tr("Для следов без известного кулдауна","For trails without a known cooldown"),()->p.trailSeconds,v->p.trailSeconds=v,2,60,1,tr(" с"," s")));
                extra.add(slider("legendaryVisuals.shadowSeconds",tr("Время теневой метки","Shadow marker duration"),tr("Оценка; настрой под сервер","Estimate; adjust to your server"),()->p.shadowSeconds,v->p.shadowSeconds=v,3,60,1,tr(" с"," s")));
                extra.add(slider("legendaryVisuals.timeBowSeconds",tr("Время метки лука","Bow marker duration"),tr("Оценка; настрой под сервер","Estimate; adjust to your server"),()->p.timeBowSeconds,v->p.timeBowSeconds=v,3,60,1,tr(" с"," s")));
            });
            r.add(disclosure("legendaryVisuals.lootSettings",tr("Настройки лута","Loot settings")));
            section(r,"legendaryVisuals.lootSettings",extra->{
                extra.add(choice("legendaryVisuals.lootStyle",tr("Вид подсветки","Highlight style"),"",()->p.lootStyle,v->p.lootStyle=v,new String[]{"MARKERS","OUTLINE"},new String[]{tr("Метки","Markers"),tr("Обводка","Outline")}));
                extra.add(bool("legendaryVisuals.beams",tr("Лучи над предметами","Loot beams"),"",()->p.beams,v->p.beams=v));
                extra.add(bool("legendaryVisuals.legendary",tr("Легендарки","Legendary items"),"",()->p.legendary,v->p.legendary=v));
                extra.add(effectColor("legendaryVisuals.legendaryColor",tr("Цвет: Легендарки","Color: Legendary items"),()->p.legendaryColor,v->p.legendaryColor=v));
                extra.add(bool("legendaryVisuals.totems",tr("Тотемы","Totems"),"",()->p.totems,v->p.totems=v));
                extra.add(effectColor("legendaryVisuals.totemColor",tr("Цвет: Тотемы","Color: Totems"),()->p.totemColor,v->p.totemColor=v));
                extra.add(bool("legendaryVisuals.enchantedApples",tr("Зачарованные яблоки","Enchanted apples"),"",()->p.enchantedApples,v->p.enchantedApples=v));
                extra.add(effectColor("legendaryVisuals.appleColor",tr("Цвет: Зачарованные яблоки","Color: Enchanted apples"),()->p.appleColor,v->p.appleColor=v));
            });
        }
        case SIZE_TIMER -> {
            var p = cfg().sizeTimer;
            r.add(info(tr("Только твой персонаж.", "Your character only."),
                    tr("≈ — оценка от изменения размера.", "≈ estimates time from the size change.")));
            r.add(slider("sizeTimer.enlargedSeconds", tr("Длительность увеличения", "Enlargement duration"), tr("Секунды действия на твоём сервере", "Effect duration on your server"), () -> p.enlargedSeconds, v -> p.enlargedSeconds=(int)v, 1, 120, 1, tr(" с", " s")));
            r.add(slider("sizeTimer.reducedSeconds", tr("Длительность уменьшения", "Reduction duration"), tr("Секунды действия на твоём сервере", "Effect duration on your server"), () -> p.reducedSeconds, v -> p.reducedSeconds=(int)v, 1, 120, 1, tr(" с", " s")));
            r.add(bool("sizeTimer.progress", tr("Полоса времени", "Progress bar"), tr("Оставшееся время эффекта", "Estimated time remaining"), () -> p.showProgress, v -> p.showProgress=v));
            widgetSettings(r,"sizeTimer",p);
        }
        case WAYPOINTS -> {
            var p = cfg().waypoints;
            r.add(new Row(42, (g,x,y,w) -> button(g,"waypoints.open",x+18,y+3,w-36,29,
                    tr("Управление метками", "Manage waypoints"), () -> WaypointsModule.openScreen(this))));
            r.add(info(tr("Метки разделены по мирам и измерениям.", "Markers belong to their world and dimension."),
                    tr("Новая метка: ", "New waypoint: ") + WaypointsModule.keyName()));
            r.add(bool("waypoints.world", tr("Точки в мире", "World markers"), tr("Название и дистанция над отмеченным местом", "Name and distance above the marked location"), () -> p.showWorld, v -> p.showWorld=v));
            r.add(bool("waypoints.list", tr("Список в HUD", "HUD list"), tr("Отдельная плашка с направлениями", "Separate panel with directions"), () -> p.showList, v -> p.showList=v));
            r.add(bool("waypoints.quickPing", tr("Быстрая метка", "Quick ping"), tr("На блоке под прицелом, только для тебя", "The block you look at, visible only to you"), () -> p.quickPing, v -> p.quickPing=v));
            r.add(info(tr("Быстрая метка: ", "Quick ping: ") + WaypointsModule.pingKeyName(),
                    tr("Shift + клавиша — сохранить точку.", "Shift + key saves a waypoint.")));
            r.add(new Row(42, (g,x,y,w) -> button(g,"waypoints.binds",x+18,y+3,w-36,29,
                    tr("Настроить клавиши", "Configure keys"), () -> ru.bloodhelper.client.modules.BindManagerScreen.open(this))));
            r.add(slider("waypoints.pingSeconds", tr("Время быстрой метки", "Ping lifetime"), tr("Повтор на том же блоке убирает метку", "Ping the same block again to remove it"), () -> p.pingSeconds, v -> p.pingSeconds=(int)v, 3, 120, 1, tr(" с", " s")));
            r.add(slider("waypoints.worldScale", tr("Размер точек в мире", "World marker size"), tr("Масштаб подписи над точкой", "Scale of the marker label"), () -> p.worldScale, v -> p.worldScale=v, .5, 1.5, .05, "×"));
            r.add(bool("waypoints.distance", tr("Расстояние", "Distance"), tr("Дистанция до каждой метки", "Distance to each marker"), () -> p.showDistance, v -> p.showDistance=v));
            r.add(bool("waypoints.coordinates", tr("Координаты", "Coordinates"), tr("Показывать рядом с меткой", "Show beside each marker"), () -> p.showCoordinates, v -> p.showCoordinates=v));
            r.add(slider("waypoints.maxVisible", tr("Видимых меток", "Visible waypoints"), tr("Ближайшие метки в HUD", "Nearest waypoints shown in the HUD"), () -> p.maxVisible, v -> p.maxVisible=(int)v, 1, 8, 1, ""));
            widgetSettings(r,"waypoints",p);
        }
        case STREAMER -> {
            var p = cfg().streamer;
            r.add(bool("streamer.chat", tr("Скрывать чат", "Hide chat"), tr("Весь чат, ввод, подсказки и история", "All chat, input, suggestions and history"), () -> p.hideChat, v -> p.hideChat=v));
            r.add(bool("streamer.coordinates", tr("Скрывать координаты", "Hide coordinates"), tr("F3, метки и координаты Death Recap", "F3, waypoints and Death Recap coordinates"), () -> p.hideCoordinates, v -> p.hideCoordinates=v));
            r.add(bool("streamer.address", tr("Скрывать сервер", "Hide server details"), tr("Адрес, название и описание в списке", "Address, server name and list description"), () -> p.hideServerAddress, v -> p.hideServerAddress=v));
            r.add(bool("streamer.nickname", tr("Скрывать свой ник", "Hide your nickname"), tr("В меню будет показано Streamer", "Display Streamer in the client menu"), () -> p.hideNickname, v -> p.hideNickname=v));
            r.add(bool("streamer.overlays", tr("Скрывать серверные плашки", "Hide server overlays"), tr("Tab, scoreboard, bossbar, titles и actionbar", "Tab, scoreboard, bossbar, titles and actionbar"), () -> p.hideServerOverlays, v -> p.hideServerOverlays=v));
            r.add(bool("streamer.nametags", tr("Скрывать имена игроков", "Hide player nametags"), tr("Ники и счёт над головами", "Names and scores above players"), () -> p.hideNametags, v -> p.hideNametags=v));
            r.add(info(tr("Быстрая клавиша: ", "Toggle key: ") + StreamerMode.keyName(),
                    tr("Назначается в управлении Minecraft.", "Set it in Minecraft Controls.")));
            r.add(info(tr("F3 скрывается целиком при защите данных.", "F3 is hidden as a whole when data is protected."),
                    tr("Чужие моды и надписи мира не фильтруются.", "Other mods and world text are not filtered.")));
        }
        case BLOODSTONE_PACK -> {
            r.add(info(tr("Bloodstone + BetterModel скачиваются при запуске", "Bloodstone + BetterModel preload at startup"),
                    tr("В фоне, до входа на сервер. Без перезагрузки ресурсов.", "In the background before joining; no resource reload.")));
            r.add(bloodstonePackStatus());
            r.add(new Row(38, (g,x,y,w) -> button(g,"resourcePack.instructions",x+18,y+2,w-36,28,
                    tr("Как подготовить ресурспаки", "Resource-pack setup"),
                    BloodstonePackNotice::showInstructions)));
        }
        case LEGENDARY_SIZE -> {
            var p = cfg().legendarySize;
            r.add(info(tr("100% — обычный размер · 50% — вдвое меньше.", "100% is original size · 50% is half size.")));
            r.add(new Row(40, (g,x,y,w) -> button(g,"legendarySize.selected",x+18,y+2,w-36,29,
                    tr("Выбрать предметы", "Choose items"), () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.HandItemScaleScreen(this)))));
            r.add(info(tr("Индивидуально выбрано: ", "Individually selected: ") + p.selectedItems.size()));
            r.add(info(tr("Размер в руке: 100% — исходный.", "Hand size: 100% is the original size.")));
            r.add(info(tr("Масштаб применяется только к обычным предметам.",
                    "Scaling applies to ordinary items.")));
        }
        case LEGENDARY_SOUNDS -> {
            var p = cfg().legendarySounds;
            r.add(info(tr("100% — исходная громкость, 0% — без звука.", "100% is original volume; 0% mutes.")));
            r.add(soundSlider("legendarySounds.volume", tr("Звуки легендарок", "Legendary weapon sounds"),
                    tr("Общая громкость звуков способностей ниже", "Overall volume of the ability sounds below"),
                    () -> p.volume, v -> p.volume = v));
            String query = search.getValue().strip().toLowerCase(Locale.ROOT);
            if (!query.equals(legendarySoundQuery)) {
                legendarySoundQuery = query;
                for (var weapon : LegendarySoundCatalog.weapons())
                    if (weapon.matches(query)) advanced.add("legendarySounds.weapon." + weapon.id());
            }
            for (var weapon : LegendarySoundCatalog.weapons()) {
                String id = "legendarySounds.weapon." + weapon.id();
                r.add(disclosure(id, tr(weapon.ru(), weapon.en())));
                section(r, id, extra -> {
                    for (var entry : weapon.entries()) {
                        extra.add(soundSlider("legendarySounds.ability." + entry.id(),
                                tr(entry.abilityRu(), entry.abilityEn()), tr(entry.noteRu(), entry.noteEn()),
                                () -> p.abilityVolume(entry.id()), v -> p.abilities.put(entry.id(), v)));
                    }
                });
            }
            r.add(choice("legendarySounds.killMode", tr("Килл-эффекты", "Kill effects"), tr("Все вместе или каждый отдельно", "All together or individually"),
                    () -> p.killEffectsMode, v -> p.killEffectsMode = v,
                    new String[]{"ALL", "SELECTED"}, new String[]{tr("Все", "All"), tr("Выборочно", "Individual")}));
            r.add(soundSlider("legendarySounds.killVolume", tr("Все килл-эффекты", "All kill effects"),
                    tr("Общий уровень, включая выборочный режим", "Master level, also in individual mode"), () -> p.killEffectsVolume, v -> p.killEffectsVolume = v));
            r.add(new Row(38, (g,x,y,w) -> button(g,"legendarySounds.killList",x+18,y+2,w-36,28,
                    tr("Настроить по отдельности", "Adjust individually"), () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.KillEffectSoundScreen(this)))));
            r.add(disclosure("legendarySounds.minecraft", tr("Общие звуки Minecraft", "Shared Minecraft sounds")));
            section(r, "legendarySounds.minecraft", extra -> {
                extra.add(info(tr("Часть легендарок использует обычные звуки.", "Some weapons use ordinary game sounds."),
                        tr("Они неотличимы от тех же звуков мира.", "They cannot be separated by sound ID.")));
                extra.add(soundSlider("legendarySounds.minecraftVolume", tr("Все звуки Minecraft", "All Minecraft sounds"),
                        tr("Включая мобов, музыку и окружение", "Includes mobs, game music and ambience"),
                        () -> p.minecraftVolume, v -> p.minecraftVolume = v));
            });
            r.add(new Row(38, (g,x,y,w) -> button(g,"legendarySounds.reset",x+18,y+2,w-36,28,
                    tr("Вернуть громкость 100%", "Reset volumes to 100%"), () -> {
                        p.volume=1; p.minecraftVolume=1; p.abilities.clear(); p.killEffectsVolume=1; p.killEffects.clear(); save();
                    })));
        }
        case COOLDOWNS -> {
            titleSetting(r, "cooldowns");
            var c = cfg().cooldowns;
            r.add(choice("cooldowns.layout", tr("Вид", "Layout"), tr("Плашки с иконкой и временем или подробный список", "Icon and timer cards or a detailed list"),
                    () -> c.layout, value -> { c.layout = value; ru.bloodhelper.client.hud.CooldownWidget.resetMotion(); },
                    new String[]{"COMPACT", "DETAILED"}, new String[]{tr("Компактный", "Compact"), tr("Подробный", "Detailed")}));
            if ("DETAILED".equals(c.layout)) {
                r.add(bool("cooldowns.names", tr("Названия предметов", "Item names"), tr("Названия рядом с иконками", "Names beside item icons"), () -> c.showNames, v -> c.showNames = v));
                r.add(bool("cooldowns.progress", tr("Полоса прогресса", "Progress bar"), tr("Оставшееся время полосой", "A bar showing remaining time"), () -> c.showProgress, v -> c.showProgress = v));
            }
            r.add(bool("cooldowns.nearCrosshair", tr("У прицела", "Near crosshair"), tr("Таймер предмета в основной руке", "Main-hand item cooldown"), () -> c.nearCrosshair, v -> c.nearCrosshair = v));
            r.add(disclosure("cooldowns.advanced", tr("Дополнительно", "More settings")));
            section(r, "cooldowns.advanced", extra -> {
                extra.add(bool("cooldowns.shadow", tr("Тень текста", "Text shadow"), tr("Тень за текстом", "Shadow behind text"), () -> c.shadow, v -> c.shadow = v));
                extra.add(bool("cooldowns.background", tr("Подложка", "Background"), tr("Подложки таймеров", "Timer backgrounds"), () -> c.background, v -> c.background = v));
                extra.add(bool("cooldowns.unknown", tr("Неизвестные предметы", "Unknown items"), tr("Неизвестные группы сервера", "Unknown server cooldown groups"), () -> c.showUnknown, v -> c.showUnknown = v));
                extra.add(choice("cooldowns.align", tr("Выравнивание", "Alignment"), tr("Привязка по горизонтали", "Horizontal anchor"), () -> c.alignment, v -> c.alignment = v, new String[]{"LEFT","CENTER","RIGHT"}, new String[]{tr("Слева", "Left"),tr("По центру", "Center"),tr("Справа", "Right")}));
                extra.add(bool("cooldowns.bottom", tr("От нижнего края", "Bottom anchor"), tr("Отступ от нижнего края", "Distance from the bottom edge"), () -> c.bottom, v -> c.bottom = v));
                positions(extra, "cooldowns", c.position);
            });
        }
        case OPPONENT_COOLDOWNS -> {
            var p = cfg().opponentCooldowns;
            r.add(info(tr("На серверах — только оформление.", "Decorative only on multiplayer servers."),
                    tr("В игре по LAN тоже не работает.", "Also disabled in LAN games.")));
            r.add(info(tr("Над ником, отдельно для каждого умения.", "Above names, one timer per ability."),
                    tr("Смена оружия не убирает отсчёт.", "Switching weapons keeps active timers.")));
            r.add(slider("opponentCooldowns.scale", tr("Размер таймеров", "Timer size"), tr("Масштаб над никами игроков", "Scale of timers above player names"), () -> p.scale, v -> p.scale = v, .5, 2, .05, "×"));
            r.add(slider("opponentCooldowns.distance", tr("Дальность показа", "Display distance"), tr("Расстояние до игрока", "Distance to the player"), () -> p.maxDistance, v -> p.maxDistance = v, 8, 64, 1, tr(" м", " m")));
            r.add(slider("opponentCooldowns.maxVisible", tr("Видимых таймеров", "Visible timers"), tr("Максимум над одним игроком", "Maximum above each player"), () -> p.maxVisible, v -> p.maxVisible = (int)v, 1, 8, 1, ""));
            r.add(bool("opponentCooldowns.background", tr("Подложка", "Background"), tr("Подложка каждого таймера", "Background behind each timer"), () -> p.background, v -> p.background = v));
            r.add(disclosure("opponentCooldowns.details", tr("Какие таймеры видны", "Which timers are visible")));
            section(r, "opponentCooldowns.details", extra -> extra.add(info(
                    tr("Только данные предметов от сервера.", "Uses only received item data."),
                    tr("Скрытый и общий КД игрока неизвестны.", "Hidden and shared cooldowns are unknown."),
                    tr("Прыжок или взмах не запускает таймер.", "Jumps and swings do not start timers."))));
        }
        case MUSIC -> {
            var p = cfg().music;
            r.add(new Row(42, (g,x,y,w) -> button(g,"music.source",x+18,y+3,w-36,29,
                    tr("Плеер: ", "Player: ") + (p.preferredSource.isEmpty() ? tr("Авто", "Auto")
                            : ru.bloodhelper.client.music.MediaSources.labelFor(p.preferredSource)),
                    () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.MediaSourceScreen(this)))));
            r.add(new Row(42, (g,x,y,w) -> button(g,"music.player",x+18,y+3,w-36,29,
                    tr("Открыть плеер", "Open player"), () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.MusicPlayerScreen(this)))));
            hudScale(r, "music", p.position, tr("Размер островка", "Island size"));
            r.add(new Row(42,(g,x,y,w)->button(g,"music.localLibrary",x+18,y+3,w-36,29,tr("Свои музыкальные файлы", "Local music files"),()->minecraft.gui.setScreen(new ru.bloodhelper.client.modules.LocalMusicScreen(this)))));
            r.add(bool("music.cover", tr("Обложка альбома", "Album artwork"), tr("Обложка текущего трека", "Current track artwork"), () -> p.showCover, v -> p.showCover = v));
            r.add(bool("music.controls", tr("Управление музыкой", "Playback controls"), tr("Кнопки плеера в HUD", "Playback buttons in the HUD"), () -> p.showControls, v -> p.showControls = v));
            r.add(bool("music.progress", tr("Прогресс трека", "Track progress"), tr("Время и прогресс трека", "Track time and progress"), () -> p.showProgress, v -> p.showProgress = v));
            r.add(bool("music.compact", tr("Компактный вид", "Compact island"), tr("Без текста песни и кнопок", "No lyrics or controls"), () -> p.compact, v -> p.compact = v));
            r.add(new Row(42, (g,x,y,w) -> button(g,"music.keybinds",x+18,y+3,w-36,29,
                    tr("Бинды музыки", "Music keybinds"), () -> minecraft.gui.setScreen(
                            new ru.bloodhelper.client.modules.BindManagerScreen(this)))));
            r.add(disclosure("music.advanced", tr("Дополнительно", "More settings")));
            section(r, "music.advanced", extra -> {
                extra.add(bool("music.idle", tr("Скрывать без музыки", "Hide when idle"), tr("Скрывать без музыки", "Hide when no music is playing"), () -> p.hideWhenIdle, v -> p.hideWhenIdle = v));
                if (!p.lyricsMode.equals("OFF")) {
                    extra.add(choice("music.animation", tr("Анимация", "Animation"), tr("Появление строк песни", "How lyric lines appear"), () -> p.lyricAnimation, v -> p.lyricAnimation = v,
                            new String[]{"FLOW","FADE","TYPEWRITER","POP","SLIDE"}, new String[]{tr("Плавная", "Flow"),tr("Затухание", "Fade"),tr("Печатная", "Typewriter"),tr("Появление", "Pop"),tr("Сдвиг", "Slide")}));
                    extra.add(choice("music.color", tr("Цвет текста", "Lyric color"), tr("Цвет текста песни", "Lyric text color"), () -> p.lyricColor, v -> p.lyricColor = v,
                            new String[]{"THEME","GRADIENT","WHITE"}, new String[]{tr("Цвет темы", "Theme"),tr("Градиент", "Gradient"),tr("Белый", "White")}));
                    extra.add(slider("music.offset", tr("Общий сдвиг текста", "Global lyrics offset"), tr("Для всех песен; плюс — раньше", "All tracks; positive means earlier"), () -> p.lyricOffsetMs, v -> p.lyricOffsetMs = (int)v, -5000,5000,100,tr(" мс", " ms")));
                }
                if (p.lyricsMode.equals("WORLD") || p.lyricsMode.equals("BOTH")) {
                    extra.add(bool("music.splitLyrics",tr("Появление по словам","Reveal by word"),tr("Слова появляются по таймкодам строки","Reveal words within each timed line"),()->p.splitLyrics,v->p.splitLyrics=v));
                    extra.add(slider("music.lyricSize",tr("Размер текста в мире","World text size"),tr("Независимо от размера островка","Independent of Island size"),()->p.lyricSize,v->p.lyricSize=v,.4,3,.1,"×"));
                    extra.add(bool("music.lyricGlow",tr("Свечение текста","Text glow"),"",()->p.lyricGlow,v->p.lyricGlow=v));
                    extra.add(bool("music.lyricShadow",tr("Тень текста","Text shadow"),"",()->p.lyricShadow,v->p.lyricShadow=v));
                    extra.add(slider("music.lines", tr("Строки в мире", "World lines"), tr("Число строк в мире", "Number of world lyric lines"), () -> p.lyricLines, v -> p.lyricLines = (int)v,1,6,1,""));
                    extra.add(slider("music.distance", tr("Расстояние", "Distance"), tr("Расстояние до текста", "Distance to world lyrics"), () -> p.lyricDistance, v -> p.lyricDistance = v,1.2,20,.1,tr(" м", " m")));
                    extra.add(slider("music.height", tr("Высота", "Height"), tr("Высота текста", "Height of world lyrics"), () -> p.lyricFloat, v -> p.lyricFloat = v,0,2,.1,tr(" м", " m")));
                    extra.add(slider("music.spread", tr("Разброс", "Spread"), tr("Ширина строк вокруг игрока", "Spread of lyrics around the player"), () -> p.lyricSpread, v -> p.lyricSpread = v,20,85,1,"°"));
                }
                positions(extra, "music", p.position, false);
            });
            if (BloodHelperClient.media().snapshot().available()) r.add(new Row(36, (g,x,y,w) -> {
                transport(g,"previous",x+18,y+3,68); transport(g,BloodHelperClient.media().snapshot().playing()?"pause":"play",x+103,y+3,68); transport(g,"next",x+188,y+3,68);
            }));
            r.add(new Row(32, (g,x,y,w) -> label(g, fit(musicStatus(),11,w-36),x+18,y+8,11,FAINT)));
        }
        case ARMOR -> {
            var p = cfg().armor;
            layoutSettings(r, "armor", () -> p.layout, v -> p.layout = v, () -> p.orientation, v -> p.orientation = v, p.position);
            r.add(choice("armor.mode", tr("Прочность", "Durability"), tr("Остаток прочности", "Remaining durability"), () -> p.durabilityMode, v -> p.durabilityMode = v,
                    new String[]{"PERCENT","POINTS"}, new String[]{tr("Проценты", "Percent"),tr("Единицы", "Points")}));
            r.add(bool("armor.names", tr("Названия предметов", "Item names"), tr("Названия надетой брони", "Equipped armor names"), () -> p.showNames, v -> p.showNames = v));
            r.add(bool("armor.hideEmpty", tr("Скрывать без брони", "Hide when empty"), tr("Скрывать без надетой брони", "Hide when no armor is equipped"), () -> p.hideWhenEmpty, v -> p.hideWhenEmpty = v));
            r.add(slider("armor.warnPercent", tr("Порог тревоги", "Warning level"), tr("Порог низкой прочности", "Low durability threshold"), () -> p.warnPercent, v -> p.warnPercent = (int)v,1,90,1,"%"));
            widgetSettings(r, "armor", p, "GROUPED".equals(p.layout), false);
        }
        case ITEM_COUNTER -> {
            var p = cfg().itemCounter;
            layoutSettings(r, "itemCounter", () -> p.layout, v -> p.layout = v, () -> p.orientation, v -> p.orientation = v, p.position);
            r.add(bool("itemCounter.names", tr("Названия предметов", "Item names"), tr("Названия рядом с количеством", "Names beside item counts"), () -> p.showNames, v -> p.showNames = v));
            r.add(bool("itemCounter.hideZero", tr("Скрывать нулевые", "Hide zero"), tr("Скрывать отсутствующие предметы", "Hide items with zero count"), () -> p.hideZero, v -> p.hideZero = v));
            r.add(slider("itemCounter.lowCount", tr("Малый запас", "Low count"), tr("Порог малого запаса", "Low stock threshold"), () -> p.lowCount, v -> p.lowCount = (int)v,0,64,1,""));
            r.add(new Row(27, (g,x,y,w) -> strong(g, tr("Выбрано: ", "Selected: ") + p.items.size() + " / " + MAX_SELECTED_ITEMS, x+18,y+5,13,TEXT)));
            r.add(disclosure("itemCounter.items", tr("Выбрать предметы", "Select items")));
            section(r, "itemCounter.items", this::itemSelection);
            widgetSettings(r, "itemCounter", p, "GROUPED".equals(p.layout), false);
        }
        case EFFECTS -> {
            var e = cfg().effects;
            String prefix = "effects";
            r.add(bool("effects.hud", tr("Список эффектов", "Effects HUD"), tr("Показывать эффекты в HUD", "Show active effects on the HUD"), () -> e.showHud, v -> e.showHud = v));
            r.add(bool(prefix + ".names", tr("Названия эффектов", "Effect names"), tr("Названия рядом с иконками", "Names beside the icons"), () -> e.showNames, v -> e.showNames = v));
            r.add(bool(prefix + ".level", tr("Уровень эффекта", "Effect level"), tr("Показывать силу эффекта", "Display the effect amplifier"), () -> e.showLevel, v -> e.showLevel = v));
            r.add(bool(prefix + ".sort", tr("Сортировать по времени", "Sort by time"), tr("Истекающие эффекты сверху", "Expiring effects first"), () -> e.sortByTime, v -> e.sortByTime = v));
            r.add(bool(prefix + ".hideVanilla", tr("Скрыть ванильные иконки", "Hide vanilla icons"), tr("Не дублировать эффекты в углу", "Avoid duplicate icons in the corner"), () -> e.hideVanilla, v -> e.hideVanilla = v));
            r.add(slider(prefix + ".maxVisible", tr("Эффектов в списке", "Visible effects"), tr("Максимум одновременно", "Maximum shown at once"), () -> e.maxVisible, v -> e.maxVisible = (int)v, 1, 12, 1, ""));
            widgetSettings(r, prefix, e);
        }
        case NOTIFICATIONS -> {
            var p = cfg().notifications;
            r.add(bool("notifications.armor", tr("Прочность брони", "Armor warnings"), tr("Порог в настройках брони", "Threshold is set in Armor HUD"), () -> p.armorWarnings, v -> p.armorWarnings = v));
            r.add(bool("notifications.items", tr("Запас предметов", "Item warnings"), tr("Порог в счётчике предметов", "Threshold is set in Item Counter"), () -> p.itemWarnings, v -> p.itemWarnings = v));
            r.add(bool("notifications.effects", tr("Эффекты заканчиваются", "Effects ending"), tr("Скорость, сила и другие полезные эффекты", "Speed, strength and other beneficial effects"), () -> p.effectWarnings, v -> p.effectWarnings = v));
            r.add(bool("notifications.effectUpdates", tr("Выдача и обновление эффектов", "Effect grants and refreshes"), tr("Дополнительные сообщения о получении эффекта", "Additional messages when receiving an effect"), () -> p.effectUpdates, v -> p.effectUpdates = v));
            r.add(bool("notifications.sound", tr("Звук", "Sound"), tr("Звук нового уведомления", "Play a sound for new alerts"), () -> p.sound, v -> p.sound = v));
            r.add(slider("notifications.effectSeconds", tr("Предупредить за", "Warn before expiry"), tr("Например: Скорость — осталось 5 с", "Example: Speed — remaining 5 s"), () -> p.effectSeconds, v -> p.effectSeconds = (int)v,1,60,1,tr(" с", " s")));
        }
        case PERFORMANCE -> {
            var p = cfg().performance;
            r.add(choice("performance.layout",tr("Размещение показателей","Metric layout"),tr("Каждый показатель можно двигать отдельно в редакторе HUD","Drag each metric independently in the HUD editor"),()->p.layout,v->p.layout=v,new String[]{"GROUPED","SEPARATE"},new String[]{tr("Общая панель","One panel"),tr("Раздельно","Separate")}));
            if("SEPARATE".equals(p.layout)||indexingSettings)for(String part:java.util.List.of("fps","ping","frame","graph"))titleSetting(r,"performance."+part);
            r.add(bool("performance.fps", "FPS", tr("Частота кадров", "Frames per second"), () -> p.showFps, v -> p.showFps = v));
            r.add(bool("performance.ping", tr("Пинг", "Ping"), tr("Задержка до сервера", "Server latency"), () -> p.showPing, v -> p.showPing = v));
            r.add(bool("performance.frameTime", tr("Время кадра", "Frame time"), tr("Время отрисовки кадра", "Time to render each frame"), () -> p.showFrameTime, v -> p.showFrameTime = v));
            r.add(bool("performance.graph", tr("График кадров", "Frame graph"), tr("График времени кадра", "Recent frame time history"), () -> p.showGraph, v -> p.showGraph = v));
            if("SEPARATE".equals(p.layout))r.add(new Row(42,(g,x,y,w)->button(g,"performance.editor",x+18,y+3,w-36,29,tr("Расставить показатели HUD","Arrange HUD metrics"),()->BloodHelperClient.openHudEditor(this))));
            widgetSettings(r, "performance", p, !"SEPARATE".equals(p.layout), true);
        }
        case SESSION -> {
            var p = cfg().session;
            r.add(choice("session.mode", tr("Режим", "Mode"), tr("Режим статистики", "Statistics mode"), () -> p.mode, v -> p.mode = v,
                    new String[]{"FFA","SMP","MEETUPS"}, new String[]{"FFA","SMP",tr("Митапы", "Meetups")}));
            r.add(info(tr("Смена режима сбрасывает статистику.", "Changing mode resets statistics.")));
            if ("FFA".equals(p.mode)) {
                r.add(info(tr("Всего убийств, наградные и время.", "Total kills, rewarded kills and time."), tr("Сообщения FFA: автоматический учёт.", "Counted from FFA server messages.")));
            } else {
                r.add(info(tr("Ванильные убийства и смерти игроков.", "Vanilla player kills and deaths."), tr("K/D и серия убийств без смерти.", "K/D and consecutive kills.")));
            }
            r.add(bool("session.time", tr("Время сессии", "Session time"), tr("Время в текущей сессии", "Time in the current session"), () -> p.showTime, v -> p.showTime = v));
            if (!"FFA".equals(p.mode)) {
                r.add(bool("session.kd", "K/D", tr("Соотношение убийств и смертей", "Kill-to-death ratio"), () -> p.showKd, v -> p.showKd = v));
                r.add(bool("session.streak", tr("Серия убийств", "Kill streak"), tr("Серия убийств без смерти", "Consecutive kills without dying"), () -> p.showStreak, v -> p.showStreak = v));
            }
            r.add(bool("session.resetOnDisconnect", tr("Сброс при выходе", "Disconnect reset"), tr("Сбрасывать при выходе с сервера", "Reset when leaving a server"), () -> p.resetOnDisconnect, v -> p.resetOnDisconnect = v));
            r.add(new Row(42, (g,x,y,w) -> button(g,"session.reset",x+18,y+3,w-36,29,tr("Сбросить сессию", "Reset session"),()->{
                SessionTracker.reset(); showNotice(tr("Статистика сессии сброшена", "Session statistics reset"));
            })));
            widgetSettings(r, "session", p);
        }
        case DEATH_RECAP -> {
            var p = cfg().deathRecap;
            r.add(new Row(42, (g,x,y,w) -> button(g, "deathRecap.open", x + 18, y + 3, w - 36, 29,
                    tr("Открыть историю смертей", "Open death history"), () -> DeathRecapModule.openScreen(this))));
            r.add(bool("deathRecap.coordinates", tr("Координаты", "Coordinates"), tr("Место и измерение смерти", "Death location and dimension"), () -> p.showCoordinates, v -> p.showCoordinates = v));
            r.add(bool("deathRecap.armor", tr("Состояние брони", "Armor state"), tr("Прочность перед смертью", "Durability before death"), () -> p.showArmor, v -> p.showArmor = v));
            r.add(bool("deathRecap.effects", tr("Активные эффекты", "Active effects"), tr("Эффекты перед смертью", "Effects before death"), () -> p.showEffects, v -> p.showEffects = v));
            r.add(slider("deathRecap.historyLimit", tr("Размер истории", "History size"), tr("Сколько смертей хранить", "Number of deaths to retain"), () -> p.historyLimit, v -> p.historyLimit = (int)v, 1, 30, 1, ""));
            var timeline = cfg().combatTimeline;
            r.add(bool("combatTimeline.enabled", tr("Хронология боя", "Combat Timeline"), tr("События перед смертью", "Events leading to your death"), () -> timeline.enabled, v -> timeline.enabled = v));
            r.add(slider("combatTimeline.seconds", tr("Глубина истории", "Time window"), tr("Последние секунды до смерти", "Seconds before death"), () -> timeline.windowSeconds, v -> timeline.windowSeconds = (int)v, 10, 60, 5, tr(" с", " s")));
            r.add(bool("combatTimeline.health", tr("Записывать здоровье", "Record health"), tr("Урон, лечение и поглощение", "Damage, healing and absorption"), () -> timeline.showHealth, v -> timeline.showHealth = v));
            r.add(bool("combatTimeline.effects", tr("Записывать эффекты", "Record effects"), tr("Начало, смена и конец эффектов", "Effect changes and expiry"), () -> timeline.showEffects, v -> timeline.showEffects = v));
            r.add(bool("combatTimeline.totems", tr("Записывать тотемы", "Record totems"), tr("Подтверждённые срабатывания тотема", "Confirmed totem activations"), () -> timeline.showTotems, v -> timeline.showTotems = v));

        }
        case CHAT_TOOLS -> {
            var p = cfg().chatTools;
            r.add(new Row(42, (g,x,y,w) -> button(g, "chatTools.open", x + 18, y + 3, w - 36, 29,
                    tr("Открыть историю чата", "Open chat history"), () -> ChatTools.openScreen(this))));
            boolean nativeChat = ru.bloodhelper.client.compat.ExternalChatPatches.loaded();
            if (nativeChat) {
                r.add(info(tr("Chat Patches подключён: даты и история сохраняются оригинальным модом.", "Chat Patches connected: original dates and history are preserved.")));
                if (ru.bloodhelper.client.compat.ExternalChatPatches.settingsAvailable()) {
                    r.add(new Row(42, (g,x,y,w) -> button(g, "chatTools.nativeSettings", x + 18, y + 3, w - 36, 29,
                            tr("Все настройки Chat Patches", "All Chat Patches settings"), () -> ru.bloodhelper.client.compat.ExternalChatPatches.openSettings(this))));
                    String[] keys = {"chatlog", "hover", "boundary", "search", "contextMenu"};
                    String[] ruNames = {"Сохранять чат между запусками", "Дата при наведении", "Разделители сессий", "Поиск в чате", "Копирование по ПКМ"};
                    String[] enNames = {"Save chat between launches", "Date on hover", "Session boundaries", "Chat search", "Right-click copying"};
                    for (int i = 0; i < keys.length; i++) {
                        String key = keys[i];
                        r.add(bool("chatTools.native." + key, tr(ruNames[i], enNames[i]), "",
                                () -> ru.bloodhelper.client.compat.ExternalChatPatches.option(key, true),
                                v -> ru.bloodhelper.client.compat.ExternalChatPatches.setOption(key, v)));
                    }
                }
            } else r.add(info(tr("Для сохранения чата между запусками установи Chat Patches.", "Install Chat Patches to preserve chat between launches.")));
            r.add(bool("chatTools.timestamps", tr("Время сообщений", "Timestamps"), tr("Сохранённое время сообщения", "Original saved message time"),
                    () -> p.timestamps,
                    v -> { p.timestamps = v; if (nativeChat) ru.bloodhelper.client.compat.ExternalChatPatches.setOption("time", v); }));
            r.add(bool("chatTools.groupDuplicates", tr("Объединять повторы", "Group repeated messages"), tr("Одна строка со счётчиком в чате и истории", "One line with a counter in chat and history"), () -> nativeChat ? ru.bloodhelper.client.compat.ExternalChatPatches.option("counter", p.groupDuplicates) : p.groupDuplicates, v -> { p.groupDuplicates = v; if (nativeChat) ru.bloodhelper.client.compat.ExternalChatPatches.setOption("counter", v); }));
            r.add(slider("chatTools.maxMessages", tr("Размер истории BloodHelper", "BloodHelper history size"), tr("Лимит истории Chat Patches — в его полных настройках", "Chat Patches history limit is in its full settings"), () -> p.maxMessages, v -> p.maxMessages = (int)v, 100, 2000, 100, ""));
        }
        }
        if (m == Module.ABILITY_GUIDE || m == Module.QUICK_COMMANDS || m == Module.WAYPOINTS || m == Module.STREAMER || m == Module.ZOOM)
            r.add(new Row(42, (g,x,y,w) -> button(g, m.id + ".bindings", x+18, y+3, w-36, 29,
                    tr("Назначить клавиши", "Configure keybinds"), () -> minecraft.gui.setScreen(
                            new ru.bloodhelper.client.modules.BindManagerScreen(this)))));
        return r;
    }
    private void pvpSettings(List<Row> r) {
        titleSetting(r, "pvp");
        var p = cfg().pvp;
        r.add(bool("pvp.progress", tr("Полоса прогресса", "Progress bar"), tr("Оставшееся время PvP", "Remaining PvP time"), () -> p.showProgress, v -> p.showProgress = v));
        r.add(bool("pvp.endNotification", tr("Конец PvP", "PvP ended"), tr("Уведомление по центру экрана", "A notice in the center of the screen"), () -> p.endNotification, v -> p.endNotification = v));
        r.add(disclosure("pvp.advanced", tr("Дополнительно", "More settings")));
        section(r, "pvp.advanced", extra -> {
            extra.add(new Row(65, (g,x,y,w) -> {
                strong(g, tr("Группа перезарядки", "Cooldown group"), x + 18, y + 2, 14, TEXT);
                border(g, x + 18, y + 26, w - 36, 28, 5, 0xFF111215, Identifier.tryParse(pvpGroup.getValue()) == null ? 0xFFDC5867 : blend(LINE, softAccent(), animate("pvp.group.focus", focused == pvpGroup ? 1 : 0)));
                field(g, pvpGroup, x + 24, y + 30, w - 48, "pvp.group");
            }));
            extra.add(bool("pvp.shadow", tr("Тень текста", "Text shadow"), tr("Тень за текстом", "Shadow behind text"), () -> p.shadow, v -> p.shadow = v));
            extra.add(bool("pvp.background", tr("Подложка", "Background"), tr("Подложка таймера", "Timer background"), () -> p.background, v -> p.background = v));
            extra.add(choice("pvp.align", tr("Выравнивание", "Alignment"), tr("Привязка по горизонтали", "Horizontal anchor"), () -> p.alignment, v -> p.alignment = v, new String[]{"LEFT","CENTER","RIGHT"}, new String[]{tr("Слева", "Left"),tr("По центру", "Center"),tr("Справа", "Right")}));
            extra.add(bool("pvp.bottom", tr("От нижнего края", "Bottom anchor"), tr("Отступ от нижнего края", "Distance from the bottom edge"), () -> p.bottom, v -> p.bottom = v));
            positions(extra, "pvp", p.position);
        });
    }
    private void alertPlacement(List<Row> rows, String id) {
        rows.add(info(tr("Использует место уведомлений.", "Uses the notification position.")));
        rows.add(new Row(42, (g,x,y,w) -> button(g, id + ".placement", x+18,y+3,w-36,29,
                tr("Разместить уведомления", "Position alerts"), () -> BloodHelperClient.openHudEditor(this))));
    }
    private void layoutSettings(List<Row> r, String id, Supplier<String> layout, Consumer<String> setLayout,
                                Supplier<String> orientation, Consumer<String> setOrientation, ClientConfig.HudPosition position) {
        r.add(choice(id + ".layout", tr("Режим", "Layout"), tr("Сборка HUD", "HUD grouping"), layout, setLayout,
                new String[]{"GROUPED", "SEPARATE"}, new String[]{tr("Все вместе", "Together"), tr("Раздельно", "Separate")}));
        if ("GROUPED".equals(layout.get())) {
            r.add(choice(id + ".orientation", tr("Ориентация", "Direction"), tr("Порядок частей", "Item direction"), orientation, setOrientation,
                    new String[]{"HORIZONTAL", "VERTICAL"}, new String[]{tr("Горизонтально", "Horizontal"), tr("Вертикально", "Vertical")}));
            hudScale(r, id, position, tr("Размер блока", "Panel size"));
        } else {
            r.add(info(tr("Перемещай части отдельно в редакторе.", "Move each part freely in the editor."),
                    tr("Колёсико над частью меняет её размер.", "Scroll over a part to change its size.")));
            r.add(new Row(42, (g,x,y,w) -> button(g, id + ".editor", x + 18, y + 3, w - 36, 29,
                    tr("Расставить части HUD", "Arrange HUD parts"), () -> BloodHelperClient.openHudEditor(this))));
        }
    }
    private void widgetSettings(List<Row> r, String id, ClientConfig.WidgetSettings p) {
        widgetSettings(r, id, p, true, true);
    }
    private void widgetSettings(List<Row> r, String id, ClientConfig.WidgetSettings p, boolean positionControls, boolean showScale) {
        titleSetting(r, id);
        r.add(disclosure(id + ".advanced", tr("Дополнительно", "More settings")));
        section(r, id + ".advanced", extra -> {
            extra.add(bool(id + ".background", tr("Подложка", "Background"), positionControls ? tr("Подложка блока", "Widget background") : tr("Подложки отдельных частей", "Backgrounds of separate parts"), () -> p.background, v -> p.background = v));
            extra.add(bool(id + ".shadow", tr("Тень текста", "Text shadow"), tr("Тень за текстом", "Shadow behind text"), () -> p.shadow, v -> p.shadow = v));
            if (!positionControls) return;
            extra.add(choice(id + ".align", tr("Выравнивание", "Alignment"), tr("Привязка по горизонтали", "Horizontal anchor"), () -> p.alignment, v -> p.alignment = v,
                    new String[]{"LEFT","CENTER","RIGHT"}, new String[]{tr("Слева", "Left"),tr("По центру", "Center"),tr("Справа", "Right")}));
            extra.add(bool(id + ".bottom", tr("От нижнего края", "Bottom anchor"), tr("Отступ от нижнего края", "Distance from the bottom edge"), () -> p.bottom, v -> p.bottom = v));
            positions(extra, id, p.position, showScale);
        });
    }

    private Row info(String... lines) {
        return new Row(10 + lines.length * 16, (g,x,y,w) -> {
            for (int i = 0; i < lines.length; i++) label(g,fit(lines[i],11,w-36),x+18,y+3+i*16,11,MUTED);
        });
    }
    private Row bloodstonePackStatus() {
        return new Row(66, (g,x,y,w) -> {
            var status = BloodstoneResourcePack.status();
            var state = cfg().resourcePack.enabled ? status.state() : BloodstoneResourcePack.State.DISABLED;
            String title = switch (state) {
                case DISABLED -> tr("Выключен", "Disabled");
                case WAITING -> tr("Ожидание сервера", "Waiting for the server");
                case PRELOADING -> tr("Подготовка двух ресурспаков", "Preparing both resource packs");
                case CACHED -> tr("Ресурспаки скачаны заранее", "Resource packs cached");
                case PRELOAD_ERROR -> tr("Не удалось подготовить все паки", "Some preloads failed");
                case LOADING -> tr("Загрузка ресурспаков", "Loading resource packs");
                case ACTIVE -> tr("Полученные паки применены", "Received packs applied");
                case ERROR -> tr("Ошибка загрузки ресурсов", "Resource-pack loading failed");
            };
            String hint = switch (state) {
                case DISABLED -> tr("Включи модуль перед входом.", "Enable before joining the server.");
                case WAITING -> tr("Зайди на Bloodstone.", "Join Bloodstone.");
                case PRELOADING -> tr("Скачано: ", "Cached: ") + status.completedPacks() + " / 2 · Bloodstone + BetterModel";
                case CACHED -> tr("2 / 2 · Применятся при входе на Bloodstone.", "2 / 2 · Applied when you join Bloodstone.");
                case PRELOAD_ERROR -> tr("При входе сервер загрузит недостающие паки.", "Missing packs will download when joining.");
                case LOADING, ACTIVE -> tr("Применено: ", "Applied: ") + status.completedPacks() + " / " + status.totalPacks();
                case ERROR -> tr("Не загружено: ", "Failed: ") + status.failedPacks()
                        + tr(". Перезайди на сервер.", ". Rejoin the server.");
            };
            strong(g,fit(title,13,w-36),x+18,y+4,13,
                    state == BloodstoneResourcePack.State.ERROR ? 0xFFDC5867 : TEXT);
            label(g,fit(hint,11,w-36),x+18,y+24,11,MUTED);
            int trackWidth = w - 36;
            rounded(g,x+18,y+47,trackWidth,3,1,ThemeColors.surface(0xFF393C44));
            // The count describes packs actually applied; it is never a made-up byte percentage.
            double progress = state == BloodstoneResourcePack.State.DISABLED ? 0 : status.progress();
            int fill = (int)Math.round(trackWidth*animate("resourcePack.progress",progress));
            if (fill > 0) rounded(g,x+18,y+47,fill,3,1,accent());
            if ((state == BloodstoneResourcePack.State.LOADING || state == BloodstoneResourcePack.State.PRELOADING) && fill < trackWidth) {
                int remaining = trackWidth - fill;
                int segment = Math.max(1, Math.min(remaining, trackWidth / 5));
                double phase = cfg().animations ? (Math.sin(frameNanos / 700_000_000d)+1)/2 : .5;
                int start = (int)Math.round((remaining-segment)*phase);
                rounded(g,x+18+fill+start,y+47,segment,3,1,alpha(accent(),120));
            }
        });
    }
    private void itemSelection(List<Row> r) {
        r.add(info(tr("Один тип суммируется по всему инвентарю.", "One total per type across your inventory."), tr("Названия и свойства не разделяют счётчик.", "Names and properties do not split counts.")));
        for (ItemPreset preset : ITEM_PRESETS) {
            r.add(bool("itemCounter.preset." + preset.key, tr(preset.description, preset.name), tr("Общий запас в инвентаре", "Total in your inventory"),
                    () -> cfg().itemCounter.items.contains(preset.itemId), v -> selectItem(preset.itemId, v)));
        }
        r.add(new Row(42, (g,x,y,w) -> button(g,"itemCounter.addHeld",x+18,y+3,w-36,29,tr("Добавить из руки", "Add held item"),this::addHeldItem)));
        r.add(info(tr("Добавить предмет из основной руки.", "Add the item in your main hand."), tr("До 8 типов: сначала сними лишний выбор.", "Up to 8 types: deselect one to add another.")));
        for (String itemId : List.copyOf(cfg().itemCounter.items)) {
            if (ITEM_PRESETS.stream().anyMatch(p -> p.itemId.equals(itemId))) continue;
            Identifier parsed = Identifier.tryParse(itemId);
            // DefaultedRegistry returns AIR for missing IDs: never use that as a label.
            boolean available = parsed != null && BuiltInRegistries.ITEM.containsKey(parsed)
                    && !new ItemStack(BuiltInRegistries.ITEM.getValue(parsed)).isEmpty();
            String name = available ? UiLanguage.text(BuiltInRegistries.ITEM.getValue(parsed).getName(new ItemStack(BuiltInRegistries.ITEM.getValue(parsed)))) : tr("Предмет не найден", "Missing item");
            r.add(new Row(52, (g,x,y,w) -> {
                strong(g,CustomFont.medium().ellipsize(name,13,w-124),x+18,y+4,13,available?TEXT:0xFFDC5867);
                label(g,fit(itemId,10,w-36),x+18,y+29,10,MUTED);
                button(g,"itemCounter.remove."+itemId,x+w-94,y+1,76,25,tr("Убрать", "Remove"),()->{selectItem(itemId,false);save();});
            }));
            if (!available) r.add(info(tr("Предмет недоступен и не учитывается.", "Unavailable items are not counted.")));
        }
    }
    private void selectItem(String itemId, boolean selected) {
        var items = cfg().itemCounter.items;
        if (!selected) { items.remove(itemId); return; }
        if (items.contains(itemId)) return;
        if (items.size() >= MAX_SELECTED_ITEMS) { showNotice(tr("Уже выбрано 8 типов. Сначала убери один предмет.", "8 types selected. Remove one item first.")); return; }
        Identifier parsed = Identifier.tryParse(itemId);
        if (parsed == null || !BuiltInRegistries.ITEM.containsKey(parsed)
                || new ItemStack(BuiltInRegistries.ITEM.getValue(parsed)).isEmpty()) {
            showNotice(tr("Этот предмет недоступен в текущей версии игры", "This item is unavailable in this game version")); return;
        }
        items.add(itemId);
    }
    private void addHeldItem() {
        if (minecraft.player == null || minecraft.player.getMainHandItem().isEmpty()) {
            showNotice(tr("Возьми нужный предмет в основную руку в игре", "Hold the item in your main hand in game")); return;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(minecraft.player.getMainHandItem().getItem()).toString();
        if (cfg().itemCounter.items.contains(itemId)) { showNotice(tr("Этот тип предмета уже выбран", "This item type is already selected")); return; }
        int before = cfg().itemCounter.items.size();
        selectItem(itemId, true);
        if (cfg().itemCounter.items.size() > before) { save(); showNotice(tr("Предмет добавлен в счётчик", "Item added to the counter")); }
    }
    private void testNotification() {
        notificationPreviewUntil = System.nanoTime() + cfg().notifications.durationSeconds * 1_000_000_000L;
    }
    private void hudScale(List<Row> r, String id, ClientConfig.HudPosition p, String title) {
        r.add(slider(id+".scale", title, tr("Размер блока на экране", "Size of this widget"), () -> p.scale / ClientConfig.DEFAULT_HUD_SCALE, v -> p.scale=v * ClientConfig.DEFAULT_HUD_SCALE,ClientConfig.MIN_HUD_SCALE / ClientConfig.DEFAULT_HUD_SCALE,ClientConfig.MAX_HUD_SCALE / ClientConfig.DEFAULT_HUD_SCALE,.05 / ClientConfig.DEFAULT_HUD_SCALE,"×"));
    }
    private void positions(List<Row> r, String id, ClientConfig.HudPosition p) {
        positions(r, id, p, true);
    }
    private void positions(List<Row> r, String id, ClientConfig.HudPosition p, boolean showScale) {
        if (showScale) hudScale(r, id, p, tr("Масштаб", "Scale"));
        r.add(slider(id+".x", tr("По горизонтали", "Horizontal"), tr("Положение по горизонтали", "Horizontal position"), () -> p.x*100, v -> p.x=v/100,0,100,1,"%"));
        r.add(slider(id+".y", tr("По вертикали", "Vertical"), tr("Положение по вертикали", "Vertical position"), () -> p.y*100, v -> p.y=v/100,0,100,1,"%"));
        r.add(new Row(42,(g,x,y,w)->button(g,id+".editor",x+18,y+3,w-36,29,tr("Открыть редактор HUD", "Open HUD Editor"),()->BloodHelperClient.openHudEditor(this))));
    }
    private Row bool(String sourceId,String name,String desc,BooleanSupplier get,Consumer<Boolean> set) {
        final String id=indexingSettings ? "search."+sourceId : sourceId;
        return searchable(38,id,name,desc,(g,x,y,w)->{
            strong(g,CustomFont.medium().ellipsize(name,14,w-80),x+18,y+3,14,TEXT);
            label(g,fit(desc,11,w-54),x+18,y+22,11,MUTED);
            checkbox(g,id,x+w-48,y+4,get.getAsBoolean(),()->{set.accept(!get.getAsBoolean());save();});
        });
    }
    private Row choice(String sourceId,String name,String desc,Supplier<String> get,Consumer<String> set,String[] values,String[] names) {
        final String id=indexingSettings ? "search."+sourceId : sourceId;
        return searchable(44,id,name,desc,(g,x,y,w)->{
            strong(g,CustomFont.medium().ellipsize(name,13,w-174),x+18,y+3,13,TEXT);
            label(g,fit(desc,10,w-174),x+18,y+24,10,MUTED);
            int index=Math.max(0,Arrays.asList(values).indexOf(get.get()));
            int bx=x+w-150, by=y+2;
            boolean selected = dropdown != null && dropdown.id.equals(id);
            double hot = animate(id + ".hover", hovered(bx, by, 132, 28) ? 1 : 0);
            double opened = animate(id + ".open", selected ? 1 : 0);
            border(g,bx,by,132,28,6,blend(ThemeColors.surface(0xFF141519),ThemeColors.surface(0xFF24262C),hot*.6),blend(ThemeColors.line(),ThemeColors.icon(0xFF6B5A65),Math.max(opened,hot*.5)));
            label(g,fit(names[index],12,104),bx+8,by+6-lift(hot),12,TEXT);
            chevron(g,bx+115,by+8,11,opened,blend(FAINT,MUTED,opened));
            if (selected) dropdown = new Dropdown(id,bx,by+31,132,values,names,dropdown.select);
            hit(id,bx,by,132,28,()->{
                focus(null);
                if(dropdown!=null&&dropdown.id.equals(id)) closeDropdown();
                else openDropdown(new Dropdown(id,bx,by+31,132,values,names,value->{set.accept(value);save();}));
            });
        });
    }
    private Row slider(String sourceId,String name,String desc,DoubleSupplier get,DoubleConsumer set,double min,double max,double step,String unit) {
        final String id=indexingSettings ? "search."+sourceId : sourceId;
        return searchable(44,id,name,desc,(g,x,y,w)->{
            label(g,fit(desc,10,w-125),x+18,y+24,10,MUTED);
            double value=get.getAsDouble();
            String val=(step>=1?Long.toString(Math.round(value)):String.format(Locale.ROOT,"%.2f",value))+unit;
            float valueWidth = CustomFont.regular().width(val,12);
            strong(g,CustomFont.medium().ellipsize(name,14,w-48-valueWidth),x+18,y+3,14,TEXT);
            label(g,val,x+w-18-valueWidth,y+3,12,softAccent());
            int sx=x+w-108,sy=y+27;
            g.fill(sx,sy,sx+90,sy+2,0xFF3C3D43);
            double target = Math.clamp((value-min)/(max-min),0,1);
            boolean held = dragging != null && dragging.id.equals(id);
            double shown = motion.value(id + ".position", target, frameNanos, cfg().animations && !held, RenderQuality.animationMillis(140));
            int progress=(int)Math.round(90*shown);
            g.fill(sx,sy,sx+progress,sy+2,accent());
            rounded(g,sx+progress-4,sy-3,8,8,4,0xFF101114);
            rounded(g,sx+progress-2,sy-1,4,4,2,softAccent());
            ClipArea clip = currentClip().intersect(new ClipArea(sx - 4, sy - 7, 98, 18));
            if(rowsInteractive && !clip.empty()) sliders.add(new Slider(id,sx,sy-7,90,18,min,max,step,set,contentClip,clip));
        });
    }
    private Row disclosure(String id,String name) {
        return new Row(32,(g,x,y,w)->{
            double hot = animate(id + ".hover", hovered(x+12,y+2,w-24,29) ? 1 : 0);
            if (hot > .01) rounded(g,x+12,y+2,w-24,29,4,alpha(0x30313A,(int)(70*hot)));
            label(g,name,x+18,y+8-lift(hot),12,blend(MUTED,TEXT,hot));
            chevron(g,x+w-31,y+9,12,animate(id + ".open",advanced.contains(id)?1:0),FAINT);
            hit(id,x+12,y+2,w-24,29,()->{if(!advanced.remove(id))advanced.add(id);closeDropdown();focus(null);});
        });
    }
    /** A full-width audio track below its label, with immediate playback updates. */
    private Row soundSlider(String sourceId, String name, String desc, DoubleSupplier get, DoubleConsumer set) {
        final String id=indexingSettings ? "search."+sourceId : sourceId;
        return searchable(64,id,name,desc, (g,x,y,w) -> {
            double value = Math.clamp(get.getAsDouble(),0,1);
            String percent = Math.round(value*100)+"%";
            float valueWidth = CustomFont.regular().width(percent,12);
            strong(g,CustomFont.medium().ellipsize(name,13,w-50-valueWidth),x+18,y+3,13,TEXT);
            label(g,percent,x+w-18-valueWidth,y+3,12,softAccent());
            label(g,fit(desc,10,w-36),x+18,y+23,10,MUTED);
            int sx=x+20, sy=y+48, sw=w-40;
            boolean held=dragging!=null && dragging.id.equals(id);
            double shown=motion.value(id+".position",value,frameNanos,cfg().animations&&!held,RenderQuality.animationMillis(140));
            int progress=(int)Math.round(sw*shown);
            rounded(g,sx,sy,sw,3,1,ThemeColors.surface(0xFF4A4D55));
            if(progress>0) rounded(g,sx,sy,progress,3,1,accent());
            rounded(g,sx+progress-5,sy-3,10,10,5,ThemeColors.surface(0xFF111318));
            rounded(g,sx+progress-3,sy-1,6,6,3,softAccent());
            ClipArea clip=currentClip().intersect(new ClipArea(sx-5,sy-7,sw+10,18));
            if(rowsInteractive&&!clip.empty()) sliders.add(new Slider(id,sx,sy-7,sw,18,0,100,1,v->{
                set.accept(v/100); LegendarySoundVolume.settingsChanged();
            },contentClip,clip));
        });
    }
    private void checkbox(GuiGraphicsExtractor g,String id,int x,int y,boolean value,Runnable action) {
        moduleSwitch(g, id, x, y, value, action);
    }
    private void button(GuiGraphicsExtractor g,String id,int x,int y,int w,int h,String text,Runnable action) {
        boolean hover=hovered(x,y,w,h);
        double amount=animate(id+".hover",hover?1:0);
        double down=pressed(id);
        border(g,x,y,w,h,4,blend(blend(ThemeColors.light()?0xFFE7EBF0:ThemeColors.surface(0xFF16171B),ThemeColors.light()?0xFFDCE3EA:ThemeColors.surface(0xFF27282D),amount),ThemeColors.light()?0xFFBCC6D2:0x090A0C,down*.45),blend(ThemeColors.line(),ThemeColors.surface(0xFF4C4B51),amount));
        String shown=fit(text,13,w-16);
        label(g,shown,x+(w-CustomFont.regular().width(shown,13))/2,y+(h-16)/2f-lift(amount)*(1-(float)down*.5f),13,blend(MUTED,TEXT,amount));
        hit(id,x,y,w,h,action);
    }
    private void transport(GuiGraphicsExtractor g,String command,int x,int y,int w) {
        String id="media."+command;
        double hover=animate(id+".hover",hovered(x,y,w,28)?1:0),down=pressed(id);
        rounded(g,x,y,w,28,5,blend(blend(ThemeColors.surface(0xFF222327),ThemeColors.surface(0xFF34343C),hover),0x101114,down*.35));
        liftedIcon(g,command,x+(w-14)/2,y+7,14,TEXT,hover*(1-down*.5));
        hit(id,x,y,w,28,()->BloodHelperClient.musicCommand(command.equals("play")||command.equals("pause")?"toggle":command));
    }
    private void openDropdown(Dropdown next) {
        boolean same = closingDropdown != null && closingDropdown.id.equals(next.id);
        if (!same) dropdownMotion.to(0, System.nanoTime(), false, 0);
        dropdown = next; closingDropdown = null; dropdownScroll = 0;
    }
    private void closeDropdown() {
        dropdownBar.release();
        if (dropdown != null) closingDropdown = dropdown;
        dropdown = null;
        if (!cfg().animations) closingDropdown = null;
    }
    private void drawDropdown(GuiGraphicsExtractor g) {
        Dropdown d = dropdown != null ? dropdown : closingDropdown;
        if(d==null)return;
        boolean interactive = dropdown != null;
        double amount = dropdownMotion.to(interactive ? 1 : 0,frameNanos,cfg().animations,RenderQuality.animationMillis(130));
        if (!interactive && amount < .001) { closingDropdown = null; return; }
        int count = Math.min(d.values.length, d.names.length);
        int contentHeight = count * 26 + 8;
        int h = Math.min(contentHeight, H - 70);
        double maxDropdownScroll = Math.max(0, contentHeight - h);
        dropdownScroll = Math.clamp(dropdownScroll, 0, maxDropdownScroll);
        int shown=(int)Math.round(h*amount);
        if (shown<=0)return;
        int x=Math.clamp(d.x,180,W-d.w-12),y=Math.clamp(d.y,60,H-h-10);
        ClipArea before=detailClip; boolean previousInteractive=rowsInteractive;
        detailClip = new ClipArea(x,y,d.w,shown); rowsInteractive=interactive;
        g.enableScissor(x,y,x+d.w,y+shown);
        try {
            border(g,x,y,d.w,shown,4,ThemeColors.surface(0xFF1B1C20),ThemeColors.surface(0xFF4C4B51));
            for(int i=0;i<count;i++){
                int yy=y+4+i*26-(int)dropdownScroll; String value=d.values[i];
                if (yy + 26 <= y) continue;
                if(yy>=y+shown)break;
                double hover=animate(d.id+".option."+value+".hover",hovered(x+3,yy,d.w-6,26)?1:0);
                if(hover>.01)rounded(g,x+3,yy,d.w-6,26,4,alpha(cfg().accent,(int)(45*hover)));
                label(g,fit(d.names[i],12,d.w-24),x+10,yy+5-lift(hover),12,TEXT);
                hit(d.id+".option."+value,x+3,yy,d.w-6,26,()->{d.select.accept(value);closeDropdown();});
            }
            scrollbar(g, x+d.w-5, y+4, Math.max(1, shown-8), dropdownScroll, maxDropdownScroll, dropdownBar);
        } finally {g.disableScissor();detailClip=before;rowsInteractive=previousInteractive;}
    }
    private static String cpuTime(double ms) { return Double.isFinite(ms) ? String.format(Locale.ROOT,"%.2f ms",ms) : "—"; }
    private void appearance(GuiGraphicsExtractor g) {
        List<Row> a=new ArrayList<>(),b=new ArrayList<>();
        a.add(new Row(42,(gg,x,y,w)->button(gg,"appearance.presets",x+18,y+4,w-36,30,tr("Темы с предпросмотром", "Preview themes"),
                () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.ThemePreviewScreen(this)))));
        a.add(choice("appearance.themeMode",tr("Тема", "Theme"),tr("Фон и цвет текста", "Background and text"),()->cfg().themeMode,v->cfg().themeMode=v,
                new String[]{"DARK","LIGHT"},new String[]{tr("Тёмная", "Dark"),tr("Светлая", "Light")}));
        a.add(new Row(64,(gg,x,y,w)->{
            strong(gg,tr("Цвет оформления", "Theme colour"),x+18,y+4,14,TEXT);
            button(gg,"appearance.theme",x+18,y+27,w-36,29,ThemeColors.hex(cfg().accent)+"  ·  "+tr("Палитра", "Palette"),this::openThemePicker);
        }));
        a.add(slider("appearance.scale",tr("Масштаб меню", "Interface scale"),tr("Размер меню", "Menu size"),()->cfg().guiScale,v->cfg().guiScale=v,.65,2.0,.05,"×"));
        a.add(bool("appearance.motion",tr("Анимации", "Animations"),tr("Плавные переходы", "Smooth transitions"),()->cfg().animations,v->cfg().animations=v));
        a.add(slider("appearance.animationSpeed",tr("Скорость анимаций", "Animation speed"),tr("Медленнее — быстрее", "Slower — faster"),()->cfg().renderQuality.animationSpeed,v->cfg().renderQuality.animationSpeed=v,.5,2,.1,"×"));
        a.add(choice("appearance.glassQuality",tr("Стекло", "Glass"),tr("Детализация", "Detail"),()->cfg().renderQuality.glassQuality,v->cfg().renderQuality.glassQuality=v,
                new String[]{"LOW","BALANCED","HIGH"},new String[]{tr("Низкое", "Low"),tr("Среднее", "Balanced"),tr("Высокое", "High")}));
        a.add(bool("appearance.surfaceShadows",tr("Тени", "Shadows"),tr("Панели и текст", "Panels and text"),()->cfg().renderQuality.shadows,v->cfg().renderQuality.shadows=v));
        a.add(bool("appearance.diagnostics",tr("Диагностика отрисовки", "Render diagnostics"),tr("Время работы GUI и HUD", "GUI and HUD CPU time"),()->cfg().renderQuality.diagnostics,v->cfg().renderQuality.diagnostics=v));
        if (cfg().renderQuality.diagnostics) {
            var metrics=RenderMetrics.snapshot();
            a.add(info("GUI "+cpuTime(metrics.guiMs())+" · HUD "+cpuTime(metrics.hudMs()),
                    tr("CPU · не время GPU", "CPU · not GPU time")));
        }
        a.add(choice("appearance.language",tr("Язык клиента", "Client language"),tr("Меню, HUD и сообщения", "Menu, HUD and message language"),()->cfg().language,this::setLanguage,new String[]{"ru","en"},new String[]{tr("Русский", "Russian"),tr("Английский", "English")}));
        a.add(new Row(56,(gg,x,y,w)->{
            strong(gg,tr("Клавиша меню", "Menu key"),x+18,y+5,14,TEXT);
            button(gg,"appearance.key",x+122,y+1,w-140,30,capturingKey?tr("Нажми…","Press…"):menuKeyName(),()->{capturingKey=true;focus(null);});
            label(gg,tr("Backspace — Right Shift","Backspace restores Right Shift"),x+18,y+36,10,MUTED);
        }));
        b.add(bool("appearance.simpleHud",tr("Простой HUD","Simple HUD"),tr("Шрифт клиента, компактные показатели без лишнего оформления","Client font, compact indicators without extra decoration"),()->cfg().simpleHud,v->cfg().simpleHud=v));
        b.add(choice("appearance.surface",tr("Стиль", "Style"),tr("Материал панелей", "Panel material"),()->cfg().surfaceStyle,v->cfg().surfaceStyle=v,
                new String[]{"LIQUID_GLASS","MATTE","OUTLINE"},new String[]{"Liquid Glass",tr("Матовый", "Matte"),tr("Контур", "Outline")}));
        b.add(bool("appearance.menuEffects", tr("Затемнять HUD в меню", "Dim HUD in menus"),
                tr("Размытие и затемнение вместе с игрой", "Blur and dim together with the game"),
                () -> cfg().hudMenuEffects, value -> cfg().hudMenuEffects = value));
        b.add(bool("appearance.hideHudInPauseMenu", tr("Скрывать HUD в меню Esc", "Hide HUD in pause menu"),
                tr("Скрывать виджеты BloodHelper, включая музыку", "Hide BloodHelper widgets, including music"),
                () -> cfg().hideHudInPauseMenu, value -> cfg().hideHudInPauseMenu = value));
        b.add(bool("appearance.readability", tr("Читаемость HUD", "HUD readability"), tr("Автоконтраст стекла и защита текста", "Adaptive glass contrast and text backing"), () -> cfg().hudAutoReadability, v -> cfg().hudAutoReadability = v));
        b.add(bool("appearance.chatHudEditor",tr("Редактор HUD в чате", "HUD editor in chat"),tr("Плашка и перемещение виджетов", "Toggle and widget dragging"),()->cfg().hudEditor.showChatEditor,v->cfg().hudEditor.showChatEditor=v));
        b.add(bool("appearance.hudAboveChat",tr("HUD поверх чата", "HUD above chat"),tr("Рисовать виджеты над чатом", "Draw widgets above chat messages"),()->cfg().hudAboveChat,v->cfg().hudAboveChat=v));
        b.add(bool("appearance.hudDetails",tr("С доп. информацией и плашкой", "Labels and panels"),tr("Шапки и фон всех виджетов", "Widget headers and backgrounds"),()->cfg().hudDetails,v->cfg().hudDetails=v));
        section(b,"appearance.panelOptions",cfg().hudDetails,extra->{
            extra.add(bool("appearance.background",tr("Подложки HUD", "HUD backgrounds"),tr("Подложки всех блоков", "Backgrounds of all HUD widgets"),()->cfg().background,v->cfg().background=v));
            extra.add(slider("appearance.opacity",tr("Непрозрачность", "Opacity"),tr("Прозрачность подложек", "Widget background opacity"),()->cfg().backgroundAlpha,v->cfg().backgroundAlpha=(int)v,0,255,1,""));
        });
        b.add(bool("appearance.shadow",tr("Тень текста", "Text shadow"),tr("Тень текста в HUD", "HUD text shadows"),()->cfg().textShadow,v->cfg().textShadow=v));
        if (ReGlassCompat.installed()) {
            b.add(searchable(52,"appearance.reglass", "ReGlass", ReGlassCompat.status(ru()), (gg,x,y,w)->{
                strong(gg,"ReGlass",x+18,y+3,14,MUTED);
                label(gg,fit(tr("Внешний мод активен", "External mod active"),11,w-54),x+18,y+22,11,MUTED);
                label(gg,fit(tr("Встроенный эффект заблокирован", "Built-in effect locked"),10,w-36),x+18,y+37,10,FAINT);
                UiDraw.roundedSolid(gg,x+w-48,y+4,28,14,7,ThemeColors.surface(0xFF353942));
                UiDraw.roundedSolid(gg,x+w-46,y+6,10,10,5,0xFF777E89);
                // No hit target: the external mod owns the only active blur renderer.
            }));
        } else b.add(bool("appearance.reglass", "ReGlass",
                ReGlassCompat.status(ru()), () -> cfg().reglassEnabled, v -> cfg().reglassEnabled = v));
        if (!ReGlassCompat.installed()) b.add(bool("appearance.reglassFullGui",tr("ReGlass на всём GUI", "ReGlass across Minecraft"),
                tr("Меню игры, инвентарь, кнопки и хотбар", "Game menus, inventory, buttons and hotbar"),
                () -> cfg().reglassFullGui, v -> cfg().reglassFullGui = v));
        if (!ReGlassCompat.installed()) b.add(bool("appearance.reglassChatMessages",
                tr("ReGlass в сообщениях чата", "ReGlass on chat messages"),
                tr("Стеклянный фон строк чата", "Glass backgrounds behind chat lines"),
                () -> cfg().reglassChatMessages, v -> cfg().reglassChatMessages = v));
        section(b,"appearance.glassOptions","LIQUID_GLASS".equals(cfg().surfaceStyle),extra->{
            extra.add(slider("appearance.glassBlur",tr("Размытие", "Blur"),tr("Мягкость фона", "Background softness"),()->cfg().glassBlur,v->cfg().glassBlur=v,0,16,1,""));
            extra.add(slider("appearance.glassRefraction",tr("Преломление", "Refraction"),tr("Линза по краям", "Edge lens"),()->cfg().glassRefraction,v->cfg().glassRefraction=v,0,10,1,""));
        });
        b.add(new Row(42,(gg,x,y,w)->button(gg,"appearance.share",x+18,y+4,w-36,30,tr("Обмен оформлением", "Share appearance"),
                () -> minecraft.gui.setScreen(new ru.bloodhelper.client.modules.AppearanceShareScreen(this)))));
        b.add(new Row(42,(gg,x,y,w)->button(gg,"appearance.hud",x+18,y+4,w-36,30,tr("Открыть редактор HUD", "Open HUD Editor"),()->BloodHelperClient.openHudEditor(this))));
        if(indexingSettings)return;
        int contentHeight = 46 + Math.max(a.stream().mapToInt(Row::height).sum(), b.stream().mapToInt(Row::height).sum());
        maxScroll = Math.max(0, CONTENT_TOP + contentHeight - CONTENT_BOTTOM);
        scroll = Math.clamp(scroll, 0, maxScroll);
        int renderedScroll = (int)Math.round(Math.clamp(animateLayout("appearance.scroll", scroll), 0, maxScroll));
        contentClip = true;
        g.enableScissor(180, CONTENT_TOP - 4, 773, CONTENT_BOTTOM);
        simpleCard(g,tr("Интерфейс", "Interface"),190,CONTENT_TOP-renderedScroll,274,a);
        simpleCard(g,"HUD",484,CONTENT_TOP-renderedScroll,274,b);
        g.disableScissor();
        contentClip = false;
        scrollbar(g, 773, CONTENT_TOP, CONTENT_BOTTOM - CONTENT_TOP, renderedScroll, maxScroll, contentBar);
    }
    private void simpleCard(GuiGraphicsExtractor g,String title,int x,int y,int w,List<Row>rows){
        int h=46+rows.stream().mapToInt(Row::height).sum();
        frame(g,x,y,w,h,5);
        UiIcons.draw(g,x==190?"palette":"grid",x+16,y+12,18,MUTED);strong(g,title,x+44,y+13,14,TEXT);
        g.fill(x+16,y+37,x+w-16,y+38,ThemeColors.line());
        int yy=y+45;for(Row row:rows){if(visible(yy,row.height()))row.draw(g,x,yy,w);yy+=row.height();}
    }
    private void profiles(GuiGraphicsExtractor g){
        frame(g,190,78,568,115,10);strong(g,tr("Сохранить настройки", "Save current settings"),208,96,15,TEXT);
        border(g,208,130,334,32,6,ThemeColors.surface(0xFF111215),blend(ThemeColors.line(),softAccent(),animate("profile.focus",focused==profileName?1:0)));
        field(g,profileName,217,136,312,"profile.name");
        button(g,"profile.save",556,130,184,32,tr("Сохранить профиль", "Save profile"),this::saveProfile);
        label(g,tr("Модули, оформление и расположение HUD","Modules, appearance and HUD positions"),208,174,11,MUTED);
        strong(g,tr("Сохранённые профили", "Saved profiles"),190,215,14,TEXT);
        contentClip=true;g.enableScissor(188,244,762,CONTENT_BOTTOM);
        int y=250-(int)Math.round(animateLayout("profile.scroll",profileScroll));
        for(String name:profiles){
            frame(g,190,y,568,52,7);strong(g,fit(name,14,294),208,y+17,14,TEXT);
            button(g,"profile.load."+name,548,y+10,85,31,tr("Загрузить", "Load"),()->loadProfile(name));
            boolean confirming=name.equals(deleteCandidate)&&System.currentTimeMillis()<deleteUntil;
            button(g,"profile.delete."+name,645,y+10,94,31,confirming?tr("Точно?", "Confirm?"):tr("Удалить", "Delete"),()->deleteProfile(name));
            y+=64;
        }
        if(profiles.isEmpty())label(g,tr("Нет сохранённых профилей","No saved profiles"),208,265,14,MUTED);
        g.disableScissor();contentClip=false;
    }
    private void about(GuiGraphicsExtractor g){
        logo(g,364,87,220);
        // A bounded reading surface keeps world lines out of small credits text.
        frame(g, 195, 215, 558, 268, 10);
        strong(g,"BLOODHELPER "+BloodHelperClient.VERSION+ru.bloodhelper.client.compat.ClientDistribution.displaySuffix(),211,228,18,TEXT);
        label(g,tr("Визуальный клиент для Bloodstone","Visual client for Bloodstone"),211,254,14,MUTED);
        label(g,"Minecraft 26.3 · Fabric",211,277,13,FAINT);
        g.fill(211,310,737,311,ThemeColors.line());
        strong(g,tr("Благодарности", "Credits"),211,326,14,TEXT);
        label(g,tr("Ресурспак Bloodstone - Trard/github", "Bloodstone resource pack - Trard/github"),211,351,13,MUTED);
        label(g,tr("Yz1kk - Cooldown мод", "Yz1kk - Cooldown mod"),211,375,13,MUTED);
        label(g,"Minions_ — WorldLyrics / AbilityTrails / LootHighlight",211,399,13,MUTED);
        label(g,"Hoetty — Better Name Visibility (MIT)",211,423,13,MUTED);
    }
    private void releaseNotice(GuiGraphicsExtractor g) {
        if (!releaseNoticeVisible()) return;
        var announcement = ru.bloodhelper.client.policy.ClientControlPolicy.global().announcement();
        frame(g, 0, H + 8, W, 76, 8);
        strong(g, tr("Новое обновление под версией: v", "New update version: v") + announcement.version()
                + tr(" вышло!", " is out!"), 18, H + 18, 14, TEXT);
        label(g, tr("Скачать можно в нашем дискорд канале:", "Download it in our Discord channel:"), 18, H + 39, 12, MUTED);
        String url = ru.bloodhelper.client.policy.ReleaseAnnouncement.DISCORD;
        int linkWidth = (int)Math.ceil(CustomFont.regular().width(url, 12));
        int color = hovered(18, H + 56, linkWidth, 17) ? 0xFFD5E9FF : 0xFF81B5FF;
        label(g, url, 18, H + 57, 12, color);
        g.fill(18, H + 71, 18 + linkWidth, H + 72, color);
    }
    private Row effectColor(String id,String name,java.util.function.IntSupplier get,java.util.function.IntConsumer set) {
        return searchable(42,id,name,"",(g,x,y,w)->button(g,id,x+18,y+3,w-36,29,name,()->{
            colorPicker=new ThemeColorPicker(get.getAsInt(),ru(),set,()->{colorPicker=null;save();});
        }));
    }
    private void lyricsSettings(List<Row> rows, ClientConfig.MusicSettings settings) {
        var lyrics = BloodHelperClient.lyrics();
        rows.add(choice("music.lyricsSource", tr("Источник текста", "Lyrics source"),
                lyrics.preferredRecord(settings).isEmpty()
                        ? tr("Авто: поиск в четырёх источниках", "Auto: search four providers")
                        : tr("Авто: выбранная запись LRCLIB", "Auto: your selected LRCLIB record"),
                () -> settings.lyricsSource, value -> settings.lyricsSource = value,
                new String[]{"AUTO", "LRCLIB", "KUGOU", "NETEASE", "LYRICS_OVH"}, new String[]{tr("Авто", "Auto"), "LRCLIB", "KuGou", "NetEase", "lyrics.ovh"}));
        if ("OFF".equals(settings.lyricsMode)) return;
        rows.add(new Row(44, (g,x,y,w) -> {
            label(g, fit(lyricsStatus(), 11, w-36), x+18, y+3, 11, TEXT);
            String detail = lyrics.status() == ru.bloodhelper.client.lyrics.LyricsService.Status.READY && lyrics.hasSyncedLyrics()
                    ? tr("Первая строка: ", "First cue: ") + lyricSeconds(lyrics.firstCueMs())
                        + tr(" · поиск ", " · lookup ") + lyricSeconds(lyrics.lookupMs())
                    : lyricIssue(lyrics.issue());
            label(g, fit(detail, 10, w-36), x+18, y+22, 10, MUTED);
        }));
        rows.add(new Row(38, (g,x,y,w) -> {
            int bw = (w-44)/2;
            button(g,"music.lyricsRetry",x+18,y+2,bw,28,tr("Повторить поиск", "Retry lookup"), lyrics::retry);
            if ("AUTO".equals(settings.lyricsSource) || "LRCLIB".equals(settings.lyricsSource)) button(g,"music.lyricsVersions",x+26+bw,y+2,bw,28,
                    lyrics.alternativesLoading() ? tr("Поиск записей…", "Finding records…") : tr("Другие записи текста", "Other lyric records"), () -> {advanced.add("music.records");lyrics.findAlternatives();});
        }));
        var variants = lyrics.variants();
        if (!variants.isEmpty() && ("AUTO".equals(settings.lyricsSource) || "LRCLIB".equals(settings.lyricsSource))) {
            rows.add(disclosure("music.records",tr("Записи LRCLIB", "LRCLIB records")));
            section(rows,"music.records",records -> {
                records.add(info(tr("Длительность / первая строка, сек.", "Duration / first cue, seconds")));
                records.add(new Row(36,(g,x,y,w) -> button(g,"music.recordAuto",x+18,y+2,w-36,27,
                        tr("Автовыбор записи", "Choose record automatically"),()->{lyrics.useAutomaticRecord(settings);save();})));
                for (var variant:variants) records.add(new Row(36,(g,x,y,w) -> {
                    String selected=lyrics.source().equals("LRCLIB") && variant.id().equals(lyrics.recordId()) ? "✓ " : "";
                    String name=selected + "#" + variant.id() + " · " + (int)Math.round(variant.durationSeconds())
                            + " / " + String.format(Locale.ROOT,"%.2f",variant.firstCueMs()/1000.);
                    button(g,"music.record."+variant.id(),x+18,y+2,w-36,27,name,()->{lyrics.selectVariant(variant.id(),settings);save();});
                }));
                variants.stream().filter(v -> v.id().equals(lyrics.recordId()) && !v.album().isBlank()).findFirst()
                        .ifPresent(v -> records.add(info(v.album())));
            });
        }
        if (lyrics.alternativesIssue() != ru.bloodhelper.client.lyrics.LyricsService.Issue.NONE)
            rows.add(info(tr("Другие записи: ", "Other records: ") + lyricIssue(lyrics.alternativesIssue())));
        if (lyrics.status() != ru.bloodhelper.client.lyrics.LyricsService.Status.READY) return;
        rows.add(slider("music.trackOffset",tr("Сдвиг этого текста", "This lyric offset"),
                tr("Плюс — раньше; кнопки ±0,1 с", "Positive = earlier; buttons ±0.1 s"),
                () -> lyrics.trackOffsetMs(settings), value -> lyrics.setTrackOffsetMs(settings,(int)value), -30_000,30_000,100,tr(" мс", " ms")));
        rows.add(new Row(38,(g,x,y,w) -> {
            int bw=(w-52)/3;
            button(g,"music.lyricsEarlier",x+18,y+2,bw,28,tr("Раньше", "Earlier"),()->{lyrics.setTrackOffsetMs(settings,lyrics.trackOffsetMs(settings)+100);save();});
            button(g,"music.lyricsLater",x+26+bw,y+2,bw,28,tr("Позже", "Later"),()->{lyrics.setTrackOffsetMs(settings,lyrics.trackOffsetMs(settings)-100);save();});
            button(g,"music.lyricsReset",x+34+bw*2,y+2,bw,28,tr("Сброс", "Reset"),()->{lyrics.setTrackOffsetMs(settings,0);save();});
        }));
        rows.add(new Row(38,(g,x,y,w) -> button(g,"music.lyricsAlign",x+18,y+2,w-36,28,
                tr("Первая строка звучит сейчас", "The first line starts now"),()->{
                    lyrics.alignFirstLineNow(settings,BloodHelperClient.media().snapshot().playbackPosition());save();
                })));
    }
    private String lyricsStatus() {
        var lyrics=BloodHelperClient.lyrics();
        String source=lyrics.source().isEmpty()?"": " · " + lyrics.source() + (lyrics.recordId().isEmpty()?"":" #"+lyrics.recordId());
        return switch(lyrics.status()) {
            case DISABLED -> tr("Текст: включи музыку", "Lyrics: start music");
            case LOADING -> tr("Текст: поиск…", "Lyrics: loading…");
            case READY -> (lyrics.hasSyncedLyrics() ? tr("Синхронизированный текст", "Synced lyrics") : tr("Текст без таймкодов · открой плеер", "Plain lyrics · open player")) + source;
            case NOT_FOUND -> tr("Нет синхронизированного текста", "No synced lyrics") + source;
            case ERROR -> tr("Источник текста не ответил", "Lyrics provider unavailable") + source;
        };
    }
    private String lyricIssue(ru.bloodhelper.client.lyrics.LyricsService.Issue issue) {
        return switch(issue) {
            case NONE -> "";
            case NO_MATCH -> tr("Нет записи с тем же исполнителем и длительностью", "No matching artist and duration");
            case UNSYNCED -> tr("Есть обычный текст, но нет таймкодов строк", "Plain lyrics exist, but have no timestamps");
            case INSTRUMENTAL -> tr("Источник пометил запись как инструментальную", "The provider marks this record instrumental");
            case MISSING_METADATA -> tr("Плеер не передал исполнителя или длительность", "Player did not provide artist or duration");
            case RATE_LIMITED -> tr("Лимит запросов; повтори немного позже", "Rate limited; retry a little later");
            case NETWORK -> tr("Ошибка сети или тайм-аут", "Network error or timeout");
            case HTTP_ERROR -> tr("Ошибка сервера источника", "Provider server error");
            case INVALID_RESPONSE -> tr("Источник вернул некорректные данные", "Provider returned invalid data");
        };
    }
    private String lyricSeconds(long ms) { return String.format(Locale.ROOT,"%.2f",ms/1000.) + tr(" с", " s"); }
    private String musicStatus(){return switch(BloodHelperClient.mediaStatus()){
        case "playing"->tr("Воспроизведение", "Playing");case "paused"->tr("На паузе", "Paused");
        case "unsupported_os"->tr("Плееры поддерживаются в Windows и Linux","Players are supported on Windows and Linux");
        case "unavailable"->{
            String detail = BloodHelperClient.media().diagnostic();
            yield detail.contains("missing_python3") ? tr("Для плееров Linux нужен Python 3", "Linux players require Python 3")
                : detail.contains("missing_busctl") ? tr("Для плееров Linux нужен busctl", "Linux players require busctl")
                : detail.contains("session_bus_unavailable") ? tr("Нет доступа к сеансу рабочего стола", "Desktop session is unavailable")
                : tr("Плеер недоступен", "Player unavailable");}
        case "no_session"->tr("Включи музыку в плеере","Start music in your player");
        case "starting"->tr("Подключение к плееру…","Connecting to player…");
        default->tr("Музыка не найдена","No music found");};}
    private void openThemePicker(){
        closeDropdown(); closingDropdown=null; focus(null); capturingKey=false; pressedControl="";
        colorPicker=new ThemeColorPicker(cfg().accent,ru(),color->{cfg().accent=color;ChatTools.refreshTimestampColors();},()->{colorPicker=null;save();});
    }
    private String menuKeyName(){return BloodHelperClient.menuKeyName();}
    private String assistantCatalog(String question) {
        // Names, descriptions and on/off states only. Never serialise the player's full configuration.
        StringBuilder out = new StringBuilder(tr("Известные модули: ", "Known modules: "));
        List<String> terms = Arrays.stream(question.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() >= 3).limit(12).toList();
        for (Module module : Module.values()) {
            String name = moduleName(module);
            if (terms.stream().anyMatch(word -> matches(module, word))) {
                out.append(name).append(" [").append(enabled(module) ? "ON" : "OFF").append("]: ")
                        .append(moduleDescription(module)).append("; ");
            }
        }
        if (out.length() < 40) for (Module module : Module.values()) out.append(moduleName(module)).append("; ");
        return ru.bloodhelper.client.assistant.AssistantKnowledge.limit(out.toString(), 800);
    }
    private ru.bloodhelper.client.assistant.AssistantActions.Result executeAssistantAction(ru.bloodhelper.client.assistant.AssistantActions.Request request) {
        return ru.bloodhelper.client.assistant.AssistantActions.execute(request, new ru.bloodhelper.client.assistant.AssistantActions.Controls() {
            private Module module(String id) {
                for (Module value : Module.values()) if (value.id.equals(id)) return value;
                throw new IllegalArgumentException("Unknown module");
            }
            public boolean allowed(String id) { return cfg().serverAllowsModule(id); }
            public boolean enabled(String id) { return BloodHelperScreen.this.enabled(module(id)); }
            public void setEnabled(String id, boolean value) {
                Module selected = module(id);
                if (BloodHelperScreen.this.enabled(selected) != value) toggleModule(selected);
                if (selected == Module.HITBOXES) ru.bloodhelper.client.modules.VisualHitboxes.visible();
            }
            public boolean open(String id) { openAssistantTarget(id); return true; }
        }, ru());
    }
    private void openAssistantTarget(String id) {
        assistant.blur(); focus(null); closeDropdown();
        if ("_profiles".equals(id)) { minecraft.gui.setScreen(new ru.bloodhelper.client.modules.ConfigProfilesScreen(this)); return; }
        if ("_themes".equals(id)) { minecraft.gui.setScreen(new ru.bloodhelper.client.modules.ThemePreviewScreen(this)); return; }
        if ("_hud".equals(id)) { BloodHelperClient.openHudEditor(this); return; }
        if ("_about".equals(id)) { page=Page.ABOUT; scroll=0; return; }
        if ("_menu".equals(id)) { search.setValue(""); page=Page.VISUALS; scroll=0; resetContentMotion(); return; }
        for (Module module : Module.values()) if (module.id.equals(id)) {
            Module shown = switch (module) {
                case CHAT_MENTIONS, CHAT_DRAFTS, COORDINATE_LINKS -> Module.CHAT_TOOLS;
                case COOLDOWN_READY, BACKGROUND_ALERTS -> Module.NOTIFICATIONS;
                default -> module;
            };
            String section = switch (module) {
                case CHAT_MENTIONS -> "chat.mentions"; case CHAT_DRAFTS -> "chat.drafts";
                case COORDINATE_LINKS -> "chat.coordinates"; case COOLDOWN_READY -> "notifications.ready";
                case BACKGROUND_ALERTS -> "notifications.desktop"; default -> "";
            };
            if (!section.isEmpty()) advanced.add(section);
            search.setValue(moduleName(shown)); page=Page.VISUALS; expanded.add(shown); scroll=0;
            resetContentMotion(); return;
        }
    }
    private void refreshProfiles(){profiles=List.copyOf(BloodHelperClient.profiles());}
    private void saveProfile(){String name=profileName.getValue().strip();if(name.isEmpty()){showNotice(tr("Введи название профиля","Enter a profile name"));focus(profileName);return;}try{BloodHelperClient.saveProfile(name);refreshProfiles();showNotice(tr("Сохранено: ","Saved: ")+name);}catch(IOException|RuntimeException e){showNotice(tr("Не удалось сохранить профиль","Could not save profile"));}}
    private void loadProfile(String name){indexedLanguage="";if(BloodHelperClient.loadProfile(name)){resetContentMotion();closeDropdown();pvpGroup.setValue(cfg().pvp.cooldownGroup);showNotice(tr("Загружено: ","Loaded: ")+name);}else showNotice(tr("Не удалось загрузить профиль","Could not load profile"));}
    private void deleteProfile(String name){if(!name.equals(deleteCandidate)||System.currentTimeMillis()>=deleteUntil){deleteCandidate=name;deleteUntil=System.currentTimeMillis()+5000;return;}boolean ok=BloodHelperClient.deleteProfile(name);deleteCandidate="";refreshProfiles();profileScroll=Math.min(profileScroll,Math.max(0,profiles.size()*64-230));showNotice(ok?tr("Профиль удалён","Profile deleted"):tr("Не удалось удалить профиль","Could not delete profile"));}
    private void save(){indexedLanguage="";BloodHelperClient.saveConfig();}
    private void showNotice(String message){notice=message;noticeUntil=System.currentTimeMillis()+5000;}
    private void focus(GuiTextField next){if(focused!=null){focused.setFocused(false);if((focused==pvpGroup||focused==watermarkText||focused==violationPhrases)&&focused!=next)save();}focused=next;if(next!=null)next.setFocused(true);}
    private void field(GuiGraphicsExtractor g,GuiTextField box,int x,int y,int w,String id){
        box.setX(x);box.setY(y);box.setWidth(w);box.render(g,(int)mouseX,(int)mouseY,0);
        ClipArea clip=currentClip().intersect(new ClipArea(x-3,y-3,w+6,24));
        if(rowsInteractive&&!clip.empty())fields.add(new FieldHit(id,box,clip.x,clip.y,clip.w,clip.h,contentClip));
    }
    private boolean contains(int x,int y,int w,int h){return mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;}
    private int clipTop(){return page==Page.PROFILES?244:CONTENT_TOP-4;}
    private ClipArea currentClip(){
        ClipArea area=contentClip?new ClipArea(180,clipTop(),593,CONTENT_BOTTOM-clipTop()):new ClipArea(0,0,W,totalHeight());
        return detailClip==null?area:area.intersect(detailClip);
    }
    private boolean visible(int y,int h){ClipArea clip=currentClip();return !clip.empty()&&y+h>clip.y&&y<clip.y+clip.h;}
    private void hit(String id,int x,int y,int w,int h,Runnable action){
        ClipArea clip=currentClip().intersect(new ClipArea(x,y,w,h));
        if(rowsInteractive&&!clip.empty())hits.add(new Hit(id,clip.x,clip.y,clip.w,clip.h,action));
    }
    private final ScrollBarDrag contentBar=new ScrollBarDrag(),dropdownBar=new ScrollBarDrag();
    private void scrollbar(GuiGraphicsExtractor g,int x,int y,int h,double value,double max,ScrollBarDrag bar){bar.configure(x,y,3,h,24,value,max);if(max<=0)return;int thumb=(int)bar.thumbHeight(),yy=(int)bar.thumbTop();rounded(g,x,y,3,h,1,0x603A3B40);rounded(g,x,yy,3,thumb,1,bar.active()?0xFFC6CAD4:0xFF8C8F98);}

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubled){
        if(capturingKey){capturingKey=false;BloodHelperClient.setMenuKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));return true;}
        if(BloodHelperClient.menuMatches(event)){onClose();return true;}
        mouseX=(event.x()-originX)/menuScale;mouseY=(event.y()-originY)/menuScale;
        if(colorPicker!=null)return colorPicker.mouseClicked(new MouseButtonEvent(mouseX,mouseY,event.buttonInfo()),doubled);
        if (assistantEnabled() && !capturingKey && assistant.mouseClicked(new MouseButtonEvent(mouseX,mouseY,event.buttonInfo()),doubled)) {
            focus(null); closeDropdown(); return true;
        }
        assistant.blur();
        if(event.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return true;
        if(dropdown!=null){
            if(dropdownBar.press(mouseX,mouseY)){dropdownScroll=dropdownBar.value();focus(null);return true;}
            for(int i=hits.size()-1;i>=0;i--){Hit h=hits.get(i);if((h.id.equals("theme.palette")||h.id.equals("language")||h.id.startsWith("language."))&&contains(h.x,h.y,h.w,h.h)){press(h.id);h.action.run();return true;}}
            for(int i=hits.size()-1;i>=0;i--){Hit h=hits.get(i);if(h.id.startsWith(dropdown.id+".option.")&&contains(h.x,h.y,h.w,h.h)){press(h.id);h.action.run();return true;}}
            closeDropdown();return true;
        }
        if(contentBar.press(mouseX,mouseY)){scroll=contentBar.value();focus(null);return true;}
        capturingKey=false;
        for(FieldHit f:fields){if(f.clipped&&(mouseY<clipTop()||mouseY>=CONTENT_BOTTOM))continue;if(contains(f.x,f.y,f.w,f.h)){focus(f.box);f.box.mouseClicked(new MouseButtonEvent(Math.clamp(mouseX,f.box.getX(),f.box.getX()+f.box.getWidth()-.01),Math.clamp(mouseY,f.box.getY(),f.box.getY()+f.box.getHeight()-.01),event.buttonInfo()),doubled);return true;}}
        focus(null);
        for(Slider s:sliders){if(s.inputClip.contains(mouseX,mouseY)&&contains(s.x-4,s.y,s.w+8,s.h)){press(s.id);dragging=s;s.set(mouseX);return true;}}
        for(int i=hits.size()-1;i>=0;i--){Hit h=hits.get(i);if(contains(h.x,h.y,h.w,h.h)){press(h.id);h.action.run();return true;}}
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){double sy=(event.y()-originY)/menuScale;if(dropdownBar.drag(sy)){dropdownScroll=dropdownBar.value();return true;}if(contentBar.drag(sy)){scroll=contentBar.value();return true;}if(colorPicker!=null)return colorPicker.mouseDragged(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()),dx/menuScale,dy/menuScale);if(assistantEnabled()&&assistant.mouseDragged(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()),dx/menuScale,dy/menuScale))return true;if(dragging!=null){dragging.set((event.x()-originX)/menuScale);return true;}return focused!=null&&focused.mouseDragged(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()),dx/menuScale,dy/menuScale);}
    @Override public boolean mouseReleased(MouseButtonEvent event){contentBar.release();dropdownBar.release();if(colorPicker!=null)return colorPicker.mouseReleased(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()));if(assistantEnabled())assistant.mouseReleased(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()));pressedControl="";if(dragging!=null){dragging=null;save();return true;}if(focused!=null)focused.mouseReleased(new MouseButtonEvent((event.x()-originX)/menuScale,(event.y()-originY)/menuScale,event.buttonInfo()));return true;}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){mouseX=(x-originX)/menuScale;mouseY=(y-originY)/menuScale;if(colorPicker!=null)return true;if(assistantEnabled()&&assistant.mouseScrolled(mouseX,mouseY,vertical))return true;if(dropdown!=null){int contentHeight=Math.min(dropdown.values.length,dropdown.names.length)*26+8;int dh=Math.min(contentHeight,H-70);int dx=Math.clamp(dropdown.x,180,W-dropdown.w-12),dy=Math.clamp(dropdown.y,60,H-dh-10);if(contains(dx,dy,dropdown.w,dh)){dropdownScroll=Math.clamp(dropdownScroll-vertical*26,0,Math.max(0,contentHeight-dh));}else closeDropdown();return true;}if((page==Page.VISUALS||page==Page.APPEARANCE)&&contains(180,CONTENT_TOP-4,596,CONTENT_BOTTOM-CONTENT_TOP+4)){scroll=Math.clamp(scroll-vertical*32,0,maxScroll);focus(null);return true;}if(page==Page.PROFILES&&contains(188,244,574,234)){profileScroll=Math.clamp(profileScroll-vertical*36,0,Math.max(0,profiles.size()*64-230));return true;}return false;}
    /** Capture before vanilla F2/F11 handling, including the bound key's repeat/release. */
    public static boolean captureKeyboard(Minecraft client,long window,int action,KeyEvent event){
        if(window!=client.getWindow().handle()||!(client.gui.screen() instanceof BloodHelperScreen screen))return false;
        InputConstants.Key physical=InputConstants.getKey(event);
        if(screen.capturedMenuPress!=null&&screen.capturedMenuPress.equals(physical)&&action!=com.mojang.blaze3d.platform.InputConstants.PRESS){
            if(action==com.mojang.blaze3d.platform.InputConstants.RELEASE)screen.capturedMenuPress=null;
            return true;
        }
        if(!screen.capturingKey)return false;
        if(action==com.mojang.blaze3d.platform.InputConstants.PRESS){screen.capturedMenuPress=physical;screen.keyPressed(event);}
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event){
        if(colorPicker!=null)return colorPicker.keyPressed(event);
        if(capturingKey){capturingKey=false;if(event.key()!=com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE){if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE)BloodHelperClient.resetMenuKey();else BloodHelperClient.setMenuKey(InputConstants.getKey(event));}return true;}
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE){if(dropdown!=null){closeDropdown();return true;}onClose();return true;}
        if(assistantEnabled()&&assistant.focused()&&assistant.keyPressed(event))return true;
        if(focused==null&&!assistant.focused()&&BloodHelperClient.menuMatches(event)){onClose();return true;}
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN&&focused==profileName){saveProfile();return true;}
        if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_TAB&&!fields.isEmpty()){int n=-1;for(int i=0;i<fields.size();i++)if(fields.get(i).box==focused)n=i;int next=n<0?(event.hasShiftDown()?fields.size()-1:0):Math.floorMod(n+(event.hasShiftDown()?-1:1),fields.size());focus(fields.get(next).box);return true;}
        return focused!=null&&focused.keyPressed(event);
    }
    @Override public boolean charTyped(CharacterEvent event){if(colorPicker!=null)return colorPicker.charTyped(event);if(assistantEnabled()&&assistant.focused())return assistant.charTyped(event);return focused!=null&&focused.charTyped(event);}
    @Override public void onClose(){BloodHelperClient.consumeMenuClicks();minecraft.gui.setScreen(parent);}
    @Override public void removed(){assistant.close();rememberNavigation();capturingKey=false;capturedMenuPress=null;save();}
    @Override public boolean isPauseScreen(){return false;}
    private record Hit(String id,int x,int y,int w,int h,Runnable action){}
    private record FieldHit(String id,GuiTextField box,int x,int y,int w,int h,boolean clipped){}
    private record Slider(String id,int x,int y,int w,int h,double min,double max,double step,DoubleConsumer setter,boolean clipped,ClipArea inputClip){void set(double mouse){double v=min+Math.clamp((mouse-x)/w,0,1)*(max-min);setter.accept(Math.clamp(min+Math.round((v-min)/step)*step,min,max));}}
    private record Dropdown(String id,int x,int y,int w,String[] values,String[] names,Consumer<String> select){}
    private record ClipArea(int x,int y,int w,int h){
        boolean empty(){return w<=0||h<=0;}
        boolean contains(double px,double py){return !empty()&&px>=x&&px<x+w&&py>=y&&py<y+h;}
        ClipArea intersect(ClipArea other){int left=Math.max(x,other.x),top=Math.max(y,other.y);return new ClipArea(left,top,Math.max(0,Math.min(x+w,other.x+other.w)-left),Math.max(0,Math.min(y+h,other.y+other.h)-top));}
    }
    @FunctionalInterface private interface RowDraw{void draw(GuiGraphicsExtractor g,int x,int y,int w);}
    private record Row(int height,RowDraw renderer){void draw(GuiGraphicsExtractor g,int x,int y,int w){renderer.draw(g,x,y,w);}}
    private record Card(Module module,int x,int y,int height,int headerHeight,List<String> description,List<Row> rows){}
    private record ItemPreset(String key,String itemId,String name,String description){}
}
