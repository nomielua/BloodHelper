package ru.bloodhelper.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.input.KeyEvent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import ru.bloodhelper.client.compat.ClientDistribution;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.config.*;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.hud.HudRenderer;
import ru.bloodhelper.client.hud.MusicWidget;
import ru.bloodhelper.client.hud.Notifications;
import ru.bloodhelper.client.hud.SessionTracker;
import ru.bloodhelper.client.modules.DeathRecapModule;
import ru.bloodhelper.client.modules.ChatTools;
import ru.bloodhelper.client.modules.OpponentCooldownTracker;
import ru.bloodhelper.client.modules.AbilityGuideModule;
import ru.bloodhelper.client.modules.QuickCommandsModule;
import ru.bloodhelper.client.modules.WaypointsModule;
import ru.bloodhelper.client.modules.StreamerMode;
import ru.bloodhelper.client.modules.ZoomModule;
import ru.bloodhelper.client.modules.ChatMentionsModule;
import ru.bloodhelper.client.modules.CooldownReadyModule;
import ru.bloodhelper.client.modules.CombatStateModule;
import ru.bloodhelper.client.modules.DropGuardModule;
import ru.bloodhelper.client.modules.ChatDraftsModule;
import ru.bloodhelper.client.modules.CoordinateLinksModule;
import ru.bloodhelper.client.modules.BackgroundAlerts;
import ru.bloodhelper.client.hud.FeatureAlerts;
import ru.bloodhelper.client.music.*;
import ru.bloodhelper.client.lyrics.LyricsService;
import ru.bloodhelper.client.lyrics.KineticLyricsRenderer;
import ru.bloodhelper.client.staff.StaffModePlaytime;

public final class BloodHelperClient implements ClientModInitializer {
    public static final String MOD_ID = "bloodhelper";
    public static final String VERSION = "1.3.9-offline";
    private static final MediaService MEDIA = new MediaService();
    private static final LyricsService LYRICS = new LyricsService();
    private static KeyMapping menu;
    private static KeyMapping staffStatsMenu;
    private static ChatHudEditor chatEditor;
    private static ChatScreen chatOwner;
    @Override public void onInitializeClient() {
        ConfigStore.init(FabricLoader.getInstance().getConfigDir());
        StaffModePlaytime.initialize(FabricLoader.getInstance().getConfigDir());
        ru.bloodhelper.client.inventory.InventoryLayoutStore.initialize(FabricLoader.getInstance().getConfigDir());
        ru.bloodhelper.client.policy.RemoteModulePolicy.initialize();
        ru.bloodhelper.client.modules.OptimizerModule.settingsChanged();
        ru.bloodhelper.client.modules.LegendarySoundVolume.settingsChanged();
        BloodstonePackNotice.initialize(config().resourcePack.enabled);
        ClientDistribution.initialize();
        ru.bloodhelper.client.modules.LunarNameTags.register();
        UiLanguage.register();
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        menu = KeyMappingHelper.registerKeyMapping(new KeyMapping(ClientDistribution.menuBindingId(), InputConstants.Type.KEYBOARD, ClientDistribution.defaultMenuKey(), category));
        staffStatsMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.staff_stats", InputConstants.Type.KEYBOARD, InputConstants.getKey("key.keyboard.f8").getValue(), category));
        MusicControlBindings.register(category);
        AbilityGuideModule.register(category);
        WaypointsModule.register(category);
        StreamerMode.register(category);
        ZoomModule.register(category);
        ru.bloodhelper.client.modules.FreeLookModule.register(category);
        ChatMentionsModule.register();
        ru.bloodhelper.client.access.StaffAccess.register(FabricLoader.getInstance().getConfigDir());
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "hud_behind_chat"), HudRenderer::renderBehindChat);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MOD_ID, "hud"), HudRenderer::render);
        HudElementRegistry.attachElementAfter(Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                Identifier.fromNamespaceAndPath(MOD_ID, "pack_notice"), (graphics, delta) -> {
                    if (Minecraft.getInstance().gui.screen() == null) {
                        ru.bloodhelper.client.gui.PvpEndNotice.render(graphics);
                        BloodstonePackNotice.render(graphics, -1, -1);
                    }
                });
        SessionTracker.register();
        KineticLyricsRenderer.register(LYRICS, MEDIA, BloodHelperClient::config);
        ru.bloodhelper.client.visuals.LegendaryVisuals.register();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ru.bloodhelper.client.hud.WatermarkWidget.joined();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            ru.bloodhelper.client.assistant.AssistantService.get().clearConversation();
            ru.bloodhelper.client.access.StaffAccess.disconnected();
            StaffModePlaytime.disconnected();
            ru.bloodhelper.client.hud.WatermarkWidget.disconnected();
            BackgroundAlerts.onDisconnected(client);
            ChatDraftsModule.reset();
            CoordinateLinksModule.reset();
            CombatStateModule.reset();
            DropGuardModule.reset();
            MEDIA.setDucking(false, config().musicDucking.reductionPercent, config().musicDucking);
            ZoomModule.reset();
            ru.bloodhelper.client.modules.FreeLookModule.reset();
            ru.bloodhelper.client.modules.PlayerMetrics.reset();
            ru.bloodhelper.client.tiers.TierService.reset();
            ru.bloodhelper.client.modules.InventoryProfiles.reset();
            ChatMentionsModule.reset();
            CooldownReadyModule.reset();
            FeatureAlerts.clear();
            OpponentCooldownTracker.clear();
            ru.bloodhelper.client.modules.SizeTimerModule.reset();
            WaypointsModule.reset();
            ru.bloodhelper.client.visuals.LegendaryVisuals.reset();
            ru.bloodhelper.client.modules.WorldVisuals.reset();
            ru.bloodhelper.client.hud.InventorySnapshot.clearCache();
            ru.bloodhelper.client.hud.CooldownTracker.clearCache();
        }));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(client -> ru.bloodhelper.client.compat.ExternalHudMods.initialize());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long restrictions=ru.bloodhelper.client.policy.ClientControlPolicy.restrictionGeneration();
            boolean controlEnabled=ru.bloodhelper.client.policy.ClientControlPolicy.enabled();
            if (restrictions!=ru.bloodhelper.client.policy.ClientControlPolicy.restrictionGeneration()) {
                if (client.gui.screen()!=null && client.gui.screen().getClass().getName().startsWith("ru.bloodhelper.client.")
                        && !(client.gui.screen() instanceof ru.bloodhelper.client.access.ControlStatusScreen))
                    client.gui.setScreen(controlEnabled ? null : new ru.bloodhelper.client.access.ControlStatusScreen());
                if (!controlEnabled) { MEDIA.suspendPlayback(); MusicWidget.cancelInteraction(); MusicWidget.clearControls(); }
            }
            if (controlEnabled && client.gui.screen() instanceof ru.bloodhelper.client.access.ControlStatusScreen)
                client.gui.setScreen(new BloodHelperScreen(null));
            ru.bloodhelper.client.access.StaffAccess.tick(client);
            StaffModePlaytime.tick(client);
            ru.bloodhelper.client.compat.ExternalHudMods.tick();
            ru.bloodhelper.client.modules.VisualHitboxes.tick(client);
            ru.bloodhelper.client.modules.PlayerMetrics.tick(client);
            ru.bloodhelper.client.modules.InventoryProfiles.tick(client);
            ru.bloodhelper.client.modules.FreeLookModule.tick(client);
            if (ru.bloodhelper.client.policy.RemoteModulePolicy.tick()) settingsChanged();
            ru.bloodhelper.client.assistant.AssistantService.get().configure(config().aiAssistant.enabled, config().aiAssistant.threads);
            ru.bloodhelper.client.modules.OptimizerModule.tick(client);
            CombatStateModule.tick(client);
            BackgroundAlerts.tick(client);
            ChatDraftsModule.tick(client);
            CoordinateLinksModule.tick(client);
            DropGuardModule.tick(client);
            if (menu.consumeClick()) {
                consumeMenuClicks();
                if (client.gui.screen() == null) client.gui.setScreen(controlEnabled ? new BloodHelperScreen(null) : new ru.bloodhelper.client.access.ControlStatusScreen());
            }
            if (staffStatsMenu.consumeClick() && client.gui.screen() == null)
                client.gui.setScreen(new ru.bloodhelper.client.staff.StaffStatsScreen(null));
            MusicControlBindings.tick(client);
            AbilityGuideModule.tick(client);
            WaypointsModule.tick(client);
            ru.bloodhelper.client.visuals.LegendaryVisuals.tick(client);
            ru.bloodhelper.client.modules.WorldVisuals.tick(client);
            ru.bloodhelper.client.modules.SizeTimerModule.tick(client);
            StreamerMode.tick(client);
            ZoomModule.tick(client);
            FeatureAlerts.tick(client);
            ChatMentionsModule.tick(client);
            CooldownReadyModule.tick(client);
            Notifications.tick(client, config());
            SessionTracker.tick(client, config());
            DeathRecapModule.tick(client);
            ChatTools.tick(client);
            OpponentCooldownTracker.tick(client, config());
            MEDIA.setControlsAllowed(ru.bloodhelper.client.policy.RemoteModulePolicy.allows("music",config().serverSafeMode));
            boolean combatDucking = config().musicDucking.enabled && CombatStateModule.active();
            MEDIA.setDucking(combatDucking, config().musicDucking.reductionPercent, config().musicDucking);
            MEDIA.setPreferredSource(config().music.preferredSource);
            MEDIA.setEnabled(controlEnabled && (config().music.enabled || config().musicDucking.enabled
                    || client.gui.screen() instanceof ru.bloodhelper.client.modules.MediaSourceScreen
                    || client.gui.screen() instanceof ru.bloodhelper.client.modules.MusicPlayerScreen
                    || client.gui.screen() instanceof ru.bloodhelper.client.modules.MusicSearchScreen
                    || client.gui.screen() instanceof ru.bloodhelper.client.modules.LocalMusicScreen));
            LYRICS.update(MEDIA.snapshot(), config().music, controlEnabled && client.gui.screen() instanceof ru.bloodhelper.client.modules.MusicPlayerScreen);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) ru.bloodhelper.client.gui.PvpEndNotice.clear();
            ru.bloodhelper.client.modules.InventoryProfiles.attach(screen);
            ru.bloodhelper.client.modules.InventorySearch.attach(screen);
            ru.bloodhelper.client.modules.SlotLockModule.attach(screen);
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !BloodstonePackNotice.click(event));
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !ru.bloodhelper.client.access.StaffAccess.hudClick(event.x(), event.y(), event.button()));
            if (screen instanceof ChatScreen chatScreen) {
                // Screen.resize replaces Fabric callbacks without running remove.
                boolean sameScreen = chatOwner == chatScreen && chatEditor != null;
                if (chatEditor != null) { if (sameScreen) chatEditor.resized(); else chatEditor.close(); }
                var editor = sameScreen ? chatEditor : new ChatHudEditor();
                chatEditor = editor;
                chatOwner = chatScreen;
                ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> editor.render(graphics, mouseX, mouseY));
                ScreenEvents.remove(screen).register(s -> {
                    editor.close();
                    if (chatEditor == editor) { chatEditor = null; chatOwner = null; }
                });
                ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !editor.click(event));
                ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> !editor.drag(event));
                ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !editor.release(event));
                ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, horizontal, vertical) -> !editor.scroll(x, y, vertical));
                ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !editor.keyPressed(event));
            } else if (!(screen instanceof ru.bloodhelper.client.gui.HudEditorScreen)) {
                ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> HudRenderer.renderScreen(graphics));
                ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !MusicWidget.click(event.x(), event.y(), event.button()));
                ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> !MusicWidget.drag(event.x(), event.y(), event.button()));
                ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !MusicWidget.release(event.button()));
                ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, horizontal, vertical) -> !MusicWidget.capturesScroll(x, y));
                ScreenEvents.remove(screen).register(s -> { MusicWidget.cancelInteraction(); MusicWidget.clearControls(); });
            }
            ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> {
                ru.bloodhelper.client.gui.PvpEndNotice.render(graphics);
                BloodstonePackNotice.render(graphics, mouseX, mouseY);
            });
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            ru.bloodhelper.client.access.StaffAccess.close();
            ru.bloodhelper.client.inventory.InventoryLayoutStore.close();
            ru.bloodhelper.client.assistant.AssistantService.get().shutdown();
            ru.bloodhelper.client.hud.NotificationInbox.flush();
            ConfigStore.save(); OpponentCooldownTracker.clear();
            BackgroundAlerts.close();
            ChatDraftsModule.reset();
            CoordinateLinksModule.reset();
            ru.bloodhelper.client.hud.InventorySnapshot.clearCache();
            ru.bloodhelper.client.hud.CooldownTracker.clearCache();
            LYRICS.close(); MEDIA.close();
            ru.bloodhelper.client.resourcepack.BloodstoneResourcePack.close();
        });
    }
    public static ClientConfig config() { return ru.bloodhelper.client.policy.RemoteModulePolicy.runtime(); }
    public static boolean isChatHudEditing() { return chatEditor != null && chatEditor.isEditing(); }
    public static void saveConfig() {
        ConfigStore.requestSave();
        settingsChanged();
    }
    private static void settingsChanged() {
        ru.bloodhelper.client.compat.ExternalHudMods.tick();
        ru.bloodhelper.client.modules.VisualHitboxes.tick(Minecraft.getInstance());
        ru.bloodhelper.client.assistant.AssistantService.get().configure(config().aiAssistant.enabled, config().aiAssistant.threads);
        ru.bloodhelper.client.modules.OptimizerModule.settingsChanged();
        BackgroundAlerts.settingsChanged();
        ChatDraftsModule.settingsChanged();
        CoordinateLinksModule.settingsChanged();
        ru.bloodhelper.client.modules.LegendarySoundVolume.settingsChanged();
        ru.bloodhelper.client.resourcepack.BloodstoneResourcePack.settingsChanged();
        BloodstonePackNotice.settingsChanged(config().resourcePack.enabled);
    }
    public static String menuKeyName() { return menu == null ? ClientDistribution.defaultMenuKeyName() : menu.getTranslatedKeyMessage().getString(); }
    public static boolean menuMatches(KeyEvent event) { return menu != null && menu.matches(event); }
    public static boolean menuMatches(net.minecraft.client.input.MouseButtonEvent event) { return menu != null && menu.matchesMouse(event); }
    public static void consumeMenuClicks() { if (menu != null) while (menu.consumeClick()) { /* drain key repeats */ } }
    public static void setMenuKey(InputConstants.Key key) {
        if (menu == null) return;
        menu.setKey(key);
        KeyMapping.resetMapping();
        consumeMenuClicks();
        // Minecraft options is authoritative, including mouse and scancode bindings.
        // Retain the legacy field for old config readers; it no longer overrides Controls.
        if (key.getType() == InputConstants.Type.KEYBOARD) ConfigStore.get().menuKey = key.getValue();
        Minecraft.getInstance().options.save();
        saveConfig();
    }
    public static void resetMenuKey() { if (menu != null) setMenuKey(menu.getDefaultKey()); }
    public static List<String> profiles() { return ConfigStore.profiles(); }
    public static void saveProfile(String name) throws java.io.IOException { ConfigStore.saveProfile(name); }
    public static boolean loadProfile(String name) { boolean result = ConfigStore.loadProfile(name); if (result) saveConfig(); return result; }
    public static boolean deleteProfile(String name) { return ConfigStore.deleteProfile(name); }
    public static void openHudEditor(Screen parent) { Minecraft.getInstance().gui.setScreen(ru.bloodhelper.client.policy.ClientControlPolicy.enabled() ? new HudEditorScreen(parent) : new ru.bloodhelper.client.access.ControlStatusScreen()); }
    public static MediaService media() { return MEDIA; }
    public static LyricsService lyrics() { return LYRICS; }
    public static String mediaStatus() { return MEDIA.status(); }
    public static void musicCommand(String command) {
        switch (command) { case "previous" -> MEDIA.previous(); case "next" -> MEDIA.next(); default -> MEDIA.playPause(); }
    }
    public static long playbackPosition() {
        return playbackPosition(MEDIA.snapshot());
    }
    public static long playbackPosition(MediaSnapshot sample) {
        return sample.playbackPosition();
    }
}
