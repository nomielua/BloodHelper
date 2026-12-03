package ru.bloodhelper.client.config;

public final class ClientConfig {
    public NotificationSoundSettings notificationSounds = new NotificationSoundSettings();
    public ChatCalculatorSettings chatCalculator = new ChatCalculatorSettings();
    public StaffCheckSettings staffChecks = new StaffCheckSettings();
    public StaffChatSettings staffChat = new StaffChatSettings();
    public StaffRulebookSettings staffRulebook = new StaffRulebookSettings();
    public SanctionSettings sanctions = new SanctionSettings();
    public HudItemControlsSettings hudItemControls = new HudItemControlsSettings();
    public StaffWorkspaceSettings staffWorkspace = new StaffWorkspaceSettings();
    public WorldVisualSettings worldVisuals = new WorldVisualSettings();
    private static PlayerDisplaySettings.CombatMetric combatMetric(double x, double y) {
        var value = new PlayerDisplaySettings.CombatMetric(); value.position = new HudPosition(x,y); return value;
    }
    private static WidgetSettings hudMetric(double x, double y) {
        var value = new WidgetSettings(); value.position = new HudPosition(x,y); return value;
    }
    public CrosshairSettings crosshair = new CrosshairSettings();
    public GeneralHudSettings generalHud = new GeneralHudSettings();
    public PlayerDisplaySettings.CombatMetric reachDisplay = new PlayerDisplaySettings.CombatMetric();
    public PlayerDisplaySettings.CombatMetric comboCounter = combatMetric(.60, .64);
    public PlayerDisplaySettings.Saturation saturation = new PlayerDisplaySettings.Saturation();
    public PlayerDisplaySettings.Hitboxes hitboxes = new PlayerDisplaySettings.Hitboxes();
    public PlayerDisplaySettings.FreeLook freeLook = new PlayerDisplaySettings.FreeLook();
    public PlayerDisplaySettings.OtherTiers otherTiers = new PlayerDisplaySettings.OtherTiers();

    public static final int DEFAULT_ACCENT = 0xFFCC171D;
    public static final double DEFAULT_HUD_SCALE = .65;
    public static final double MIN_HUD_SCALE = .35;
    public static final double MAX_HUD_SCALE = 2;
    public int schemaVersion = 4;
    /** Global, config-only policy. Loading a display profile must not override it. */
    public boolean serverSafeMode = false;
    public AiAssistantSettings aiAssistant = new AiAssistantSettings();
    public AspectRatioSettings aspectRatio = new AspectRatioSettings();
    public MotionBlurSettings motionBlur = new MotionBlurSettings();
    public OptimizerSettings optimizer = new OptimizerSettings();
    public NameVisibilitySettings betterNameVisibility = new NameVisibilitySettings();
    public String language = "ru";
    public int accent = DEFAULT_ACCENT;
    public String themeMode = "DARK";
    public HudEditorSettings hudEditor = new HudEditorSettings();
    public RenderQualitySettings renderQuality = new RenderQualitySettings();
    public boolean textShadow = true;
    public boolean background = true;
    public boolean hudAboveChat = true;
    public boolean hudMenuEffects = true;
    public boolean hideHudInPauseMenu = false;
    public boolean hudAutoReadability = false;
    public boolean inventorySearch = false;
    public boolean inventoryProfiles = false;
    public InventoryUiSettings inventoryUi = new InventoryUiSettings();
    public SkinsSettings skins = new SkinsSettings();
    /** Retained only for legacy configuration imports. Screenshots require an explicit copy click. */
    public boolean screenshotAutoCopy = false;
    public SpectatorTimerSettings spectatorTimer = new SpectatorTimerSettings();
    public StaffStatsSettings staffStats = new StaffStatsSettings();
    public ChatViolationsSettings chatViolations = new ChatViolationsSettings();
    public boolean nicknameCopy = false;
    public boolean commandLayout = false;
    public boolean screenshotActions = false;
    public boolean hudDetails = true;
    public boolean simpleHud;
    public java.util.Map<String, Boolean> hudTitles = new java.util.LinkedHashMap<>();
    public boolean hudTitle(String key) { return !simpleHud && hudDetails && !Boolean.FALSE.equals(hudTitles.get(key)); }
    public void setHudTitle(String key, boolean show) { if (show) hudTitles.remove(key); else hudTitles.put(key, false); }
    public int backgroundColor = 0xFF100D0E;
    public int backgroundAlpha = 200;
    public boolean animations = true;
    public String surfaceStyle = "LIQUID_GLASS";
    public boolean reglassEnabled = false;
    public boolean reglassFullGui = true;
    public boolean reglassChatMessages = true;
    public double glassBlur = 6;
    public double glassRefraction = 3;
    public double guiScale = 1.0;
    public int menuKey = 344;
    public CooldownSettings cooldowns = new CooldownSettings();
    public OpponentCooldownSettings opponentCooldowns = new OpponentCooldownSettings();
    public LegendarySoundSettings legendarySounds = new LegendarySoundSettings();
    public LegendarySizeSettings legendarySize = new LegendarySizeSettings();
    public LegendaryVisualSettings legendaryVisuals = new LegendaryVisualSettings();
    public BloodstonePackSettings resourcePack = new BloodstonePackSettings();
    public PvpSettings pvp = new PvpSettings();
    public MusicSettings music = new MusicSettings();
    public ArmorSettings armor = new ArmorSettings();
    public ItemCounterSettings itemCounter = new ItemCounterSettings();
    public NotificationSettings notifications = new NotificationSettings();
    public PerformanceSettings performance = new PerformanceSettings();
    public SessionSettings session = new SessionSettings();
    public EffectsSettings effects = new EffectsSettings();
    public DeathRecapSettings deathRecap = new DeathRecapSettings();
    public boolean loginGuard = true;
    public HeadsSettings heads = new HeadsSettings();
    public CirclesSettings bloodstoneCircles = new CirclesSettings();
    public ChatToolsSettings chatTools = new ChatToolsSettings();
    public AbilityGuideSettings abilityGuide = new AbilityGuideSettings();
    public QuickCommandsSettings quickCommands = new QuickCommandsSettings();
    public WaypointSettings waypoints = new WaypointSettings();
    public SizeTimerSettings sizeTimer = new SizeTimerSettings();
    public StreamerSettings streamer = new StreamerSettings();
    public ZoomSettings zoom = new ZoomSettings();
    public DeathScreenshotSettings deathScreenshot = new DeathScreenshotSettings();
    public ChatMentionsSettings chatMentions = new ChatMentionsSettings();
    public CooldownReadySettings cooldownReady = new CooldownReadySettings();
    public CombatTimelineSettings combatTimeline = new CombatTimelineSettings();
    public CombatHudSettings combatHud = new CombatHudSettings();
    public MusicDuckingSettings musicDucking = new MusicDuckingSettings();
    public DropGuardSettings dropGuard = new DropGuardSettings();
    public SlotLockSettings slotLocks = new SlotLockSettings();
    public ShulkerPreviewSettings shulkerPreview = new ShulkerPreviewSettings();
    public ChatDraftsSettings chatDrafts = new ChatDraftsSettings();
    public CoordinateLinksSettings coordinateLinks = new CoordinateLinksSettings();
    public BackgroundAlertsSettings backgroundAlerts = new BackgroundAlertsSettings();
    public DiscordPresenceSettings discordPresence = new DiscordPresenceSettings();
    public WatermarkSettings watermark = new WatermarkSettings();
    public CpsSettings cps = new CpsSettings();

    public boolean serverAllowsModule(String id) {
        return ru.bloodhelper.client.policy.RemoteModulePolicy.allows(id, serverSafeMode);
    }
    public boolean betterNameVisibilityEnabled() { return betterNameVisibility.enabled && serverAllowsModule("betterNameVisibility"); }
    /** Legendary item highlighting is prohibited by the server rules and is never active. */
    public boolean legendaryVisualsEnabled() { return false; }
    public boolean opponentCooldownsEnabled() { return opponentCooldowns.enabled && serverAllowsModule("opponentCooldowns"); }

    public boolean pvpTimerEnabled() { return combatHud.enabled && pvp.enabled; }
    public boolean combatLayoutEnabled() { return combatHud.enabled && combatHud.useCombatLayout; }

    public static class HudPosition {
        public double x;
        public double y;
        public double scale = DEFAULT_HUD_SCALE;
        public HudPosition() {}
        public HudPosition(double x, double y) { this.x = x; this.y = y; }
    }
    public static final class CooldownSettings {
        public boolean enabled = false;
        public String layout = "COMPACT";
        public boolean nearCrosshair = false;
        public boolean showNames = true;
        public boolean showProgress = true;
        public boolean showUnknown = true;
        public boolean shadow = true;
        public boolean background = true;
        public String alignment = "LEFT";
        public boolean bottom = false;
        public HudPosition position = new HudPosition(0.02, 0.35);
    }
    public static final class PvpSettings {
        public boolean enabled = false;
        public boolean endNotification = true;
        public String cooldownGroup = "minecraft:trident";
        public boolean showProgress = true;
        public boolean shadow = true;
        public boolean background = true;
        public String alignment = "RIGHT";
        public boolean bottom = false;
        public HudPosition position = new HudPosition(0.98, 0.08);
    }
    /** World labels follow players; these settings deliberately have no draggable HUD position. */
    public static final class OpponentCooldownSettings {
        public boolean enabled = false;
        public double scale = 1;
        public double maxDistance = 32;
        public int maxVisible = 4;
        public boolean background = true;
        public boolean abilityIcons = true;
    }
    public static final class MusicSettings {
        public int hudLyricLines = 1;
        public String preferredSource = "";
        public boolean enabled = false;
        public boolean showCover = true;
        public boolean showProgress = true;
        public boolean showControls = true;
        public boolean hideWhenIdle = false;
        public boolean compact = false;
        public String lyricsMode = "ISLAND";
        public String lyricsSource = "AUTO";
        public String lyricAnimation = "FLOW";
        public String lyricColor = "THEME";
        public boolean splitLyrics = true;
        public int lyricOffsetMs = 0;
        public LyricsPreferences lyricAdjustments = new LyricsPreferences();
        public int lyricLines = 3;
        public double lyricDistance = 6.0;
        public double lyricSize = 1.0;
        public boolean lyricGlow = true;
        public boolean lyricShadow = true;
        public double lyricSpread = 65.0;
        public double lyricFloat = 0.3;
        public HudPosition position = new HudPosition(0.5, 0.035);
    }

    /** Keep this config key for compatibility with existing weapon-volume profiles. */
    public static final class LegendarySoundSettings {
        public boolean enabled = false;
        public double volume = 1;
        public double minecraftVolume = 1;
        public java.util.Map<String, Double> abilities = new java.util.LinkedHashMap<>();
        public String killEffectsMode = "ALL";
        public double killEffectsVolume = 1;
        public java.util.Map<String, Double> killEffects = new java.util.LinkedHashMap<>();
        public double killEffectVolume(String id) {
            Double value = killEffects == null ? null : killEffects.get(id);
            return value == null ? 1 : finite(value, 1, 0, 1);
        }
        public double abilityVolume(String id) {
            Double value = abilities == null ? null : abilities.get(id);
            return value == null ? 1 : finite(value, 1, 0, 1);
        }
    }

    /** Fresh installs prepare Bloodstone packs; saved explicit choices are preserved. */
    public static final class BloodstonePackSettings {
        public boolean enabled = true;
    }

    public static class WidgetSettings {
        public boolean enabled = false;
        public boolean background = true;
        public boolean shadow = true;
        public String alignment = "LEFT";
        public boolean bottom = false;
        public HudPosition position = new HudPosition(.02, .5);
    }
    public static final class ArmorSettings extends WidgetSettings {
        public String layout = "GROUPED";
        public String orientation = "HORIZONTAL";
        public java.util.Map<String, HudPosition> parts = new java.util.LinkedHashMap<>();
        public HudPosition partPosition(String slot) {
            return parts.computeIfAbsent(slot, key -> armorPartDefault(key));
        }
        public String durabilityMode = "PERCENT";
        public boolean showNames = false;
        public boolean hideWhenEmpty = true;
        public int warnPercent = 20;
        public ArmorSettings() { position = new HudPosition(.02, .63); }
    }
    public static final class ItemCounterSettings extends WidgetSettings {
        public String layout = "GROUPED";
        public String orientation = "HORIZONTAL";
        public java.util.Map<String, HudPosition> parts = new java.util.LinkedHashMap<>();
        public HudPosition partPosition(String itemId) {
            return parts.computeIfAbsent(itemId, key -> itemPartDefault(Math.max(0, items.indexOf(key))));
        }
        public java.util.List<String> items = new java.util.ArrayList<>(java.util.List.of(
                "minecraft:totem_of_undying", "minecraft:ender_pearl", "minecraft:golden_apple", "minecraft:arrow"));
        public boolean showNames = false;
        public boolean hideZero = false;
        public int lowCount = 3;
        public ItemCounterSettings() { position = new HudPosition(.5, .12); alignment = "CENTER"; bottom = true; }
    }
    public static final class NotificationSettings extends WidgetSettings {
        public boolean armorWarnings = true;
        public boolean itemWarnings = true;
        public boolean effectWarnings = true;
        public boolean effectUpdates = true;
        public boolean sound = false;
        public int effectSeconds = 5;
        public int durationSeconds = 4;
        public int maxVisible = 3;
        public NotificationSettings() { position = new HudPosition(.98, .78); alignment = "RIGHT"; }
    }
    public static final class PerformanceSettings extends WidgetSettings {
        public boolean showFps = true;
        public boolean showPing = true;
        public boolean showFrameTime = true;
        public boolean showGraph = true;
        public String layout = "GROUPED";
        public java.util.Map<String,HudPosition> parts = new java.util.LinkedHashMap<>();
        public HudPosition partPosition(String key) {
            int index=switch(key){case "ping"->1;case "frame"->2;case "graph"->3;default->0;};
            return parts.computeIfAbsent(key,ignored->new HudPosition(.02+index*.22,.13));
        }
        public void sanitizeParts() {
            if(!"SEPARATE".equals(layout))layout="GROUPED";
            if(parts==null)parts=new java.util.LinkedHashMap<>();
            parts.entrySet().removeIf(e->e.getKey()==null||!java.util.Set.of("fps","ping","frame","graph").contains(e.getKey())||e.getValue()==null);
            parts.replaceAll((key,value)->position(value,.02,.13));
        }
        public PerformanceSettings() { position = new HudPosition(.02, .035); }
    }
    public static final class SessionSettings extends WidgetSettings {
        public String mode = "FFA";
        public boolean showTime = true;
        public boolean showKd = true;
        public boolean showStreak = true;
        public boolean resetOnDisconnect = true;
        // Literal server-message template. {killer} and {victim} are player-name slots.
        public String killMessageTemplate = "";
        public SessionSettings() { position = new HudPosition(.98, .35); alignment = "RIGHT"; }
    }

    public static final class EffectsSettings extends WidgetSettings {
        public boolean showHud = true;
        public boolean showNames = true;
        public boolean showLevel = true;
        public boolean sortByTime = true;
        public boolean hideVanilla = false;
        public int maxVisible = 5;
        public EffectsSettings() { position = new HudPosition(.98, .51); alignment = "RIGHT"; }
    }
    public static final class DeathRecapSettings {
        public boolean enabled = false;
        public boolean showCoordinates = true;
        public boolean showArmor = true;
        public boolean showEffects = true;
        public int historyLimit = 10;
    }
    public static final class ChatToolsSettings {
        public boolean enabled = false;
        public boolean timestamps = true;
        public boolean groupDuplicates = true;
        public int maxMessages = 500;
    }

    public void sanitize() {
        if (staffRulebook == null) staffRulebook = new StaffRulebookSettings();
        staffRulebook.sanitize();
        if (staffChat == null) staffChat = new StaffChatSettings();
        staffChat.sanitize();
        if (staffChecks == null) staffChecks = new StaffCheckSettings();
        staffChecks.sanitize();
        if (chatCalculator == null) chatCalculator = new ChatCalculatorSettings();
        chatCalculator.sanitize();
        if (notificationSounds == null) notificationSounds = new NotificationSoundSettings();
        notificationSounds.sanitize();
        if (sanctions == null) sanctions = new SanctionSettings(); sanctions.sanitize();
        if (hudItemControls == null) hudItemControls = new HudItemControlsSettings(); hudItemControls.sanitize();
        if (staffWorkspace == null) staffWorkspace = new StaffWorkspaceSettings(); staffWorkspace.sanitize();
        if (worldVisuals == null) worldVisuals = new WorldVisualSettings(); worldVisuals.sanitize();
        screenshotAutoCopy = false;
        if (spectatorTimer == null) spectatorTimer = new SpectatorTimerSettings(); widget(spectatorTimer, new SpectatorTimerSettings());
        if (staffStats == null) staffStats = new StaffStatsSettings(); widget(staffStats, new StaffStatsSettings());
        if (chatViolations == null) chatViolations = new ChatViolationsSettings(); chatViolations.sanitize();
        if (crosshair == null) crosshair = new CrosshairSettings(); crosshair.sanitize();
        if (generalHud == null) generalHud = new GeneralHudSettings(); generalHud.sanitize();
        if (reachDisplay == null) reachDisplay = new PlayerDisplaySettings.CombatMetric(); reachDisplay.sanitize();
        if (comboCounter == null) comboCounter = combatMetric(.60, .64); comboCounter.sanitize();
        if (saturation == null) saturation = new PlayerDisplaySettings.Saturation(); sanitizeWidget(saturation, new PlayerDisplaySettings.Saturation());
        if (hitboxes == null) hitboxes = new PlayerDisplaySettings.Hitboxes(); hitboxes.sanitize();
        if (freeLook == null) freeLook = new PlayerDisplaySettings.FreeLook(); freeLook.sanitize();
        if (skins == null) skins = new SkinsSettings(); skins.sanitize();
        if (otherTiers == null) otherTiers = new PlayerDisplaySettings.OtherTiers(); otherTiers.sanitize();

        if (aiAssistant == null) aiAssistant = new AiAssistantSettings();
        aiAssistant.sanitize();
        if (aspectRatio == null) aspectRatio = new AspectRatioSettings();
        aspectRatio.sanitize();
        if (motionBlur == null) motionBlur = new MotionBlurSettings();
        motionBlur.normalize();
        if (hudTitles == null) hudTitles = new java.util.LinkedHashMap<>();
        hudTitles.entrySet().removeIf(e -> e.getKey() == null || e.getKey().length() > 96 || e.getValue() == null);
        if(hudTitles.size()>256){var iterator=hudTitles.entrySet().iterator();for(int i=0;iterator.hasNext();i++){iterator.next();if(i>=256)iterator.remove();}}
        if (optimizer == null) optimizer = new OptimizerSettings();
        optimizer.sanitize();
        if (betterNameVisibility == null) betterNameVisibility = new NameVisibilitySettings();
        betterNameVisibility.sanitize();
        boolean compactUpgrade = schemaVersion < 3;
        if (schemaVersion < 2) {
            // Upgrade the former defaults while retaining explicitly chosen colours.
            if ((accent & 0xFFFFFF) == 0xE13F4F) accent = 0xFFCC171D;
            if ((backgroundColor & 0xFFFFFF) == 0x101116) backgroundColor = 0xFF100D0E;
        }
        if (schemaVersion < 4 && Double.isFinite(guiScale) && Math.abs(guiScale - 1) > .0001)
            guiScale /= .70; // Preserve a deliberately compact old size under the new 1x baseline.
        schemaVersion = 4;
        language = "en".equals(language) ? "en" : "ru";
        accent |= 0xFF000000;
        themeMode = oneOf(themeMode, "DARK", "LIGHT");
        if (hudEditor == null) hudEditor = new HudEditorSettings();
        hudEditor.sanitize();
        if (renderQuality == null) renderQuality = new RenderQualitySettings();
        renderQuality.sanitize();
        backgroundColor |= 0xFF000000;
        backgroundAlpha = Math.clamp(backgroundAlpha, 0, 255);
        surfaceStyle = oneOf(surfaceStyle, "LIQUID_GLASS", "MATTE", "OUTLINE");
        glassBlur = finite(glassBlur, 6, 0, 16);
        glassRefraction = finite(glassRefraction, 3, 0, 10);
        guiScale = finite(guiScale, 1, 0.65, 2);
        if (menuKey < 32 || menuKey > 348) menuKey = 344;
        if (cooldowns == null) cooldowns = new CooldownSettings();
        if (opponentCooldowns == null) opponentCooldowns = new OpponentCooldownSettings();
        if (legendarySounds == null) legendarySounds = new LegendarySoundSettings();
        if (legendarySize == null) legendarySize = new LegendarySizeSettings();
        legendarySize.sanitize();
        if (resourcePack == null) resourcePack = new BloodstonePackSettings();
        legendarySounds.volume = finite(legendarySounds.volume, 1, 0, 1);
        legendarySounds.minecraftVolume = finite(legendarySounds.minecraftVolume, 1, 0, 1);
        if (legendarySounds.abilities == null) legendarySounds.abilities = new java.util.LinkedHashMap<>();
        var safeSoundVolumes = new java.util.LinkedHashMap<String, Double>();
        for (var entry : legendarySounds.abilities.entrySet()) {
            if (safeSoundVolumes.size() >= 256) break;
            String id = entry.getKey();
            if (id == null || !id.matches("[a-z0-9_.-]{1,80}")) continue;
            safeSoundVolumes.put(id, entry.getValue() == null ? 1 : finite(entry.getValue(), 1, 0, 1));
        }
        legendarySounds.abilities = safeSoundVolumes;
        legendarySounds.killEffectsMode = oneOf(legendarySounds.killEffectsMode, "ALL", "SELECTED");
        legendarySounds.killEffectsVolume = finite(legendarySounds.killEffectsVolume, 1, 0, 1);
        var safeKillVolumes = new java.util.LinkedHashMap<String, Double>();
        if (legendarySounds.killEffects != null) for (var entry : legendarySounds.killEffects.entrySet()) {
            if (!ru.bloodhelper.client.modules.KillEffectSoundCatalog.contains(entry.getKey())) continue;
            safeKillVolumes.put(entry.getKey(), entry.getValue() == null ? 1 : finite(entry.getValue(), 1, 0, 1));
        }
        legendarySounds.killEffects = safeKillVolumes;
        opponentCooldowns.scale = finite(opponentCooldowns.scale, 1, .5, 2);
        opponentCooldowns.maxDistance = finite(opponentCooldowns.maxDistance, 32, 8, 64);
        opponentCooldowns.maxVisible = Math.clamp(opponentCooldowns.maxVisible, 1, 8);
        if (pvp == null) pvp = new PvpSettings();
        if (music == null) music = new MusicSettings();
        music.hudLyricLines = Math.clamp(music.hudLyricLines, 1, 3);
        cooldowns.position = position(cooldowns.position, .02, .35);
        pvp.position = position(pvp.position, .98, .08);
        music.position = position(music.position, .5, .035);
        cooldowns.alignment = alignment(cooldowns.alignment);
        cooldowns.layout = oneOf(cooldowns.layout, "COMPACT", "DETAILED");
        pvp.alignment = alignment(pvp.alignment);
        if (pvp.cooldownGroup == null || !pvp.cooldownGroup.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) pvp.cooldownGroup = "minecraft:trident";
        music.preferredSource = ru.bloodhelper.client.music.MediaSources.cleanId(music.preferredSource);
        music.lyricsSource = oneOf(music.lyricsSource, "AUTO", "LRCLIB", "KUGOU", "NETEASE", "LYRICS_OVH");
        music.lyricsMode = oneOf(music.lyricsMode, "OFF", "ISLAND", "WORLD", "BOTH");
        music.lyricAnimation = oneOf(music.lyricAnimation, "FLOW", "TYPEWRITER", "POP", "SLIDE", "FADE");
        music.lyricColor = oneOf(music.lyricColor, "THEME", "GRADIENT", "WHITE");
        music.lyricOffsetMs = Math.clamp(music.lyricOffsetMs, -5000, 5000);
        if (music.lyricAdjustments == null) music.lyricAdjustments = new LyricsPreferences();
        music.lyricAdjustments.sanitize();
        music.lyricLines = Math.clamp(music.lyricLines, 1, 6);
        music.lyricDistance = finite(music.lyricDistance, 6, 1.2, 20);
        music.lyricSize = finite(music.lyricSize, 1, .4, 3);
        music.lyricSpread = finite(music.lyricSpread, 65, 20, 85);
        music.lyricFloat = finite(music.lyricFloat, .3, 0, 2);
        if (armor == null) armor = new ArmorSettings();
        if (itemCounter == null) itemCounter = new ItemCounterSettings();
        if (notifications == null) notifications = new NotificationSettings();
        if (performance == null) performance = new PerformanceSettings();
        if (session == null) session = new SessionSettings();
        widget(armor, new ArmorSettings()); widget(itemCounter, new ItemCounterSettings());
        widget(notifications, new NotificationSettings()); widget(performance, new PerformanceSettings());
        widget(session, new SessionSettings());
        armor.layout = oneOf(armor.layout, "GROUPED", "SEPARATE");
        armor.orientation = oneOf(armor.orientation, "HORIZONTAL", "VERTICAL");
        if (armor.parts == null) armor.parts = new java.util.LinkedHashMap<>();
        armor.parts.keySet().removeIf(key -> key == null || !java.util.List.of("head", "chest", "legs", "feet").contains(key));
        for (String slot : java.util.List.of("head", "chest", "legs", "feet")) {
            var defaults = armorPartDefault(slot);
            armor.parts.put(slot, position(armor.parts.get(slot), defaults.x, defaults.y));
        }
        itemCounter.layout = oneOf(itemCounter.layout, "GROUPED", "SEPARATE");
        itemCounter.orientation = oneOf(itemCounter.orientation, "HORIZONTAL", "VERTICAL");
        armor.durabilityMode = oneOf(armor.durabilityMode, "PERCENT", "POINTS");
        armor.warnPercent = Math.clamp(armor.warnPercent, 1, 90);
        itemCounter.lowCount = Math.clamp(itemCounter.lowCount, 0, 64);
        if (itemCounter.items == null) itemCounter.items = new ItemCounterSettings().items;
        itemCounter.items = new java.util.ArrayList<>(itemCounter.items.stream()
                .filter(java.util.Objects::nonNull).map(String::strip)
                .filter(id -> id.length() <= 128 && id.matches("[a-z0-9_.-]+:[a-z0-9/._-]+"))
                .distinct().limit(8).toList());
        if (itemCounter.parts == null) itemCounter.parts = new java.util.LinkedHashMap<>();
        // Retain positions for temporarily deselected items, with a bounded profile size.
        var safeParts = new java.util.LinkedHashMap<String, HudPosition>();
        for (String id : itemCounter.items) {
            var defaults = itemPartDefault(itemCounter.items.indexOf(id));
            safeParts.put(id, position(itemCounter.parts.get(id), defaults.x, defaults.y));
        }
        for (var entry : itemCounter.parts.entrySet()) {
            if (safeParts.size() >= 256) break;
            String id = entry.getKey();
            if (id == null || id.length() > 128 || !id.matches("[a-z0-9_.-]+:[a-z0-9/._-]+") || safeParts.containsKey(id)) continue;
            var defaults = itemPartDefault(0);
            safeParts.put(id, position(entry.getValue(), defaults.x, defaults.y));
        }
        itemCounter.parts = safeParts;
        notifications.effectSeconds = Math.clamp(notifications.effectSeconds, 1, 60);
        notifications.durationSeconds = Math.clamp(notifications.durationSeconds, 2, 10);
        notifications.maxVisible = Math.clamp(notifications.maxVisible, 1, 4);
        if (effects == null) effects = new EffectsSettings();
        widget(effects, new EffectsSettings());
        effects.maxVisible = Math.clamp(effects.maxVisible, 1, 12);
        if (deathRecap == null) deathRecap = new DeathRecapSettings();
        deathRecap.historyLimit = Math.clamp(deathRecap.historyLimit, 1, 30);
        if (heads == null) heads = new HeadsSettings();
        if (bloodstoneCircles == null) bloodstoneCircles = new CirclesSettings();
        if (chatTools == null) chatTools = new ChatToolsSettings();
        chatTools.maxMessages = Math.clamp(chatTools.maxMessages, 100, 2000);
        if (abilityGuide == null) abilityGuide = new AbilityGuideSettings();
        if (quickCommands == null) quickCommands = new QuickCommandsSettings();
        if (waypoints == null) waypoints = new WaypointSettings();
        if (legendaryVisuals == null) legendaryVisuals = new LegendaryVisualSettings();
        legendaryVisuals.sanitize();
        if (sizeTimer == null) sizeTimer = new SizeTimerSettings();
        widget(sizeTimer, new SizeTimerSettings()); sizeTimer.sanitize();
        if (streamer == null) streamer = new StreamerSettings();
        abilityGuide.sanitize(); quickCommands.sanitize(); waypoints.sanitize(); streamer.sanitize();
        if (zoom == null) zoom = new ZoomSettings();
        if (deathScreenshot == null) deathScreenshot = new DeathScreenshotSettings();
        zoom.sanitize();
        deathScreenshot.sanitize();
        if (chatMentions == null) chatMentions = new ChatMentionsSettings();
        if (cooldownReady == null) cooldownReady = new CooldownReadySettings();
        if (combatTimeline == null) combatTimeline = new CombatTimelineSettings();
        if (combatHud == null) combatHud = new CombatHudSettings();
        if (musicDucking == null) musicDucking = new MusicDuckingSettings();
        if (dropGuard == null) dropGuard = new DropGuardSettings();
        chatMentions.sanitize();
        cooldownReady.sanitize();
        combatTimeline.sanitize();
        combatHud.sanitize();
        combatHud.migrateModules(pvp);
        combatHud.migrateCooldownPreset(cooldowns);
        musicDucking.sanitize();
        dropGuard.sanitize();
        if (slotLocks == null) slotLocks = new SlotLockSettings();
        slotLocks.sanitize();
        if (inventoryUi == null) inventoryUi = new InventoryUiSettings();
        inventoryUi.sanitize();
        if (shulkerPreview == null) shulkerPreview = new ShulkerPreviewSettings();
        if (chatDrafts == null) chatDrafts = new ChatDraftsSettings();
        if (coordinateLinks == null) coordinateLinks = new CoordinateLinksSettings();
        if (backgroundAlerts == null) backgroundAlerts = new BackgroundAlertsSettings();
        shulkerPreview.sanitize();
        chatDrafts.sanitize();
        coordinateLinks.sanitize();
        backgroundAlerts.sanitize();
        if (discordPresence == null) discordPresence = new DiscordPresenceSettings();
        discordPresence.sanitize();
        if (watermark == null) watermark = new WatermarkSettings();
        widget(watermark, new WatermarkSettings());
        watermark.sanitize();
        if (cps == null) cps = new CpsSettings();
        widget(cps, new CpsSettings());
        cps.windowSeconds = Math.clamp(cps.windowSeconds, 1, 5);
        if (!"SIMPLE".equals(cps.style)) cps.style = "BLOODHELPER";
        performance.sanitizeParts();
        session.mode = oneOf(session.mode, "FFA", "SMP", "MEETUPS");
        if (session.killMessageTemplate == null) session.killMessageTemplate = "";
        session.killMessageTemplate = session.killMessageTemplate.replaceAll("[\\p{Cntrl}]", "").strip();
        if (session.killMessageTemplate.length() > 256) session.killMessageTemplate = "";
        if (compactUpgrade) {
            // Version 1.1.0 used scale 1 for every new widget. Upgrade that previous
            // default once; keep other user-selected scales and all saved anchors.
            for (HudPosition p : new HudPosition[]{cooldowns.position, pvp.position, music.position,
                    armor.position, itemCounter.position, notifications.position, performance.position, session.position}) {
                if (p.scale == 1) p.scale = DEFAULT_HUD_SCALE;
            }
        }

    }
    private static HudPosition armorPartDefault(String slot) {
        int index = switch (slot) { case "chest" -> 1; case "legs" -> 2; case "feet" -> 3; default -> 0; };
        return new HudPosition(.02, .55 + index * .10);
    }
    private static HudPosition itemPartDefault(int index) {
        return new HudPosition(.28 + (index % 2) * .22, .80 - (index / 2) * .10);
    }
    public static void sanitizeWidget(WidgetSettings value, WidgetSettings defaults) { widget(value, defaults); }
    private static void widget(WidgetSettings value, WidgetSettings defaults) {
        value.position = position(value.position, defaults.position.x, defaults.position.y);
        value.alignment = oneOf(value.alignment, defaults.alignment, "LEFT", "CENTER", "RIGHT");
    }
    private static HudPosition position(HudPosition value, double x, double y) {
        if (value == null) value = new HudPosition(x, y);
        value.x = finite(value.x, x, 0, 1);
        value.y = finite(value.y, y, 0, 1);
        value.scale = finite(value.scale, DEFAULT_HUD_SCALE, MIN_HUD_SCALE, MAX_HUD_SCALE);
        return value;
    }
    private static double finite(double value, double fallback, double min, double max) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }
    private static String alignment(String value) { return oneOf(value, "LEFT", "CENTER", "RIGHT"); }
    private static String oneOf(String value, String... options) {
        for (String option : options) if (option.equals(value)) return option;
        return options[0];
    }
}
