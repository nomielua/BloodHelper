package ru.bloodhelper.client.hud;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.gui.UiLanguage;
import ru.bloodhelper.client.gui.RenderMetrics;
import ru.bloodhelper.client.gui.RenderQuality;
import ru.bloodhelper.client.modules.CombatHudModule;

/** Coordinates widgets; each widget owns its presentation, using one placement model. */
public final class HudRenderer {
    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(double px, double py) { return px >= x && py >= y && px < x + width && py < y + height; }
    }
    private static final CombatHudMotion combatMotion = new CombatHudMotion();
    private static final Map<String, Double> renderedScales = new LinkedHashMap<>();
    private static boolean renderedCombatLayout;
    private static final Map<String, Bounds> bounds = new LinkedHashMap<>();
    private static final Map<String, Bounds> readOnlyBounds = Collections.unmodifiableMap(bounds);
    private static final Map<String, Long> appeared = new LinkedHashMap<>();
    private static final Map<String, Long> seen = new LinkedHashMap<>();
    private static final CooldownTracker.Snapshot EMPTY_COOLDOWNS = new CooldownTracker.Snapshot(List.of(), null);
    private static Object lastWorld, lastConfig;
    private static boolean lastPreview, lastEditing, motionActive;
    private HudRenderer() {}
    public static Map<String, Bounds> bounds() { return readOnlyBounds; }
    public static boolean hiddenInPauseMenu() {
        var mc = Minecraft.getInstance();
        return BloodHelperClient.config().hideHudInPauseMenu
                && mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen;
    }
    public static boolean renderedCombatLayout() { return renderedCombatLayout; }
    public static double renderedScale(String key) { return renderedScales.getOrDefault(key, 1.0); }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        PerformanceTracker.frame();
        var mc = Minecraft.getInstance();
        if (!BloodHelperClient.config().music.enabled) MusicWidget.releaseCover();
        if (hiddenInPauseMenu() || mc.player == null || mc.gui.hud.isHidden()
                || mc.gui.screen() instanceof ru.bloodhelper.client.gui.HudEditorScreen) {
            bounds.clear();
            MusicWidget.clearControls();
            MusicWidget.cancelInteraction();
            renderedScales.clear();
            resetMotion();
            return;
        }
        if (screenOverlay() || !BloodHelperClient.config().hudAboveChat
                || mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) return;
        renderAll(g, false, false);
    }
    public static void renderBehindChat(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc=Minecraft.getInstance();
        if (hiddenInPauseMenu() || screenOverlay() || BloodHelperClient.config().hudAboveChat || mc.player==null || mc.gui.hud.isHidden()
                || mc.gui.screen() instanceof ru.bloodhelper.client.gui.HudEditorScreen) return;
        renderAll(g,false,BloodHelperClient.isChatHudEditing());
    }
    /** Cursor screens blur/dim their backdrop before this live HUD layer is submitted. */
    public static boolean screenOverlay() {
        var mc = Minecraft.getInstance();
        return !hiddenInPauseMenu() && !BloodHelperClient.config().hudMenuEffects && mc.player != null && !mc.gui.hud.isHidden() && mc.gui.screen() != null
                && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)
                && !(mc.gui.screen() instanceof ru.bloodhelper.client.gui.HudEditorScreen)
                && !(mc.gui.screen() instanceof ru.bloodhelper.client.gui.BackgroundMenuScreen)
                && !mc.mouseHandler.isMouseGrabbed();
    }
    public static void renderScreen(GuiGraphicsExtractor g) {
        if (!screenOverlay()) return;
        g.nextStratum();
        renderAll(g, false, false);
        // The Island keeps its own interactive overlay; renderWidgets skips it here.
        boolean previous=ru.bloodhelper.client.gui.SimpleHud.enter(BloodHelperClient.config().simpleHud);
        try{MusicWidget.renderScreen(g);}finally{ru.bloodhelper.client.gui.SimpleHud.restore(previous);}
    }

    public static void renderChat(GuiGraphicsExtractor g) {
        if(BloodHelperClient.config().hudAboveChat)renderAll(g, false, BloodHelperClient.isChatHudEditing());
    }
    public static void renderPreview(GuiGraphicsExtractor g) { renderAll(g, true, false); }
    public static void renderCombatPreview(GuiGraphicsExtractor g) { renderAll(g, false, true); }

    private static void renderAll(GuiGraphicsExtractor g, boolean preview, boolean editingEnabledOnly) {
        var config = BloodHelperClient.config();
        if (!preview && !editingEnabledOnly && !HudRenderPlan.hasWidgets(config)) {
            bounds.clear(); renderedScales.clear(); renderedCombatLayout = false;
            MusicWidget.clearControls(); MusicWidget.cancelInteraction(); MusicWidget.releaseCover();
            HeldCooldownWidget.clear(); resetMotion();
            return;
        }
        long measurement = RenderMetrics.begin();
        boolean previous = ru.bloodhelper.client.gui.SimpleHud.enter(BloodHelperClient.config().simpleHud);
        try { renderWidgets(g, preview, editingEnabledOnly); if(!preview&&!editingEnabledOnly)HeldCooldownWidget.render(g,BloodHelperClient.config()); }
        finally { ru.bloodhelper.client.gui.SimpleHud.restore(previous); RenderMetrics.endHud(measurement); }
    }

    private static void renderWidgets(GuiGraphicsExtractor g, boolean preview, boolean editingEnabledOnly) {
        var c = BloodHelperClient.config();
        Object world = Minecraft.getInstance().level;
        if (!motionActive || lastWorld != world || lastConfig != c || lastPreview != preview || lastEditing != editingEnabledOnly) resetMotion();
        lastWorld = world; lastConfig = c; lastPreview = preview; lastEditing = editingEnabledOnly; motionActive = true;
        bounds.clear();
        renderedScales.clear();
        renderedCombatLayout = CombatHudModule.beginFrame(c);
        MusicWidget.clearControls();
        if (!c.music.enabled) MusicWidget.releaseCover();
        // Most users enable only a few widgets. Disabled cooldown modules must not
        // scan all inventory/equipment and cooldown groups on every rendered frame.
        var snapshot = c.cooldowns.enabled || c.pvpTimerEnabled() ? CooldownTracker.snapshot(c) : EMPTY_COOLDOWNS;
        if (!renderedCombatLayout) renderCombatWidgets(g, c, snapshot, preview);
        if (c.watermark.enabled || preview) WatermarkWidget.render(g, c, preview);
        if (c.cps.enabled || preview) CpsWidget.render(g, c, preview);
        if ((c.music.enabled || preview) && (preview || !MusicWidget.screenOverlay())) MusicWidget.render(g, c, preview);
        if (!renderedCombatLayout && (c.armor.enabled || preview)) ArmorWidget.render(g, c, preview);
        if (c.itemCounter.enabled || preview) ItemCounterWidget.render(g, c, preview);
        GeneralHudWidget.render(g, c, preview);
        if (c.performance.enabled || preview) PerformanceWidget.render(g, c, preview);
        if (c.session.enabled || preview) SessionWidget.render(g, c, preview);
        if (c.notifications.enabled || FeatureAlerts.enabled(c) || preview) NotificationWidget.render(g, c, preview);
        if ((c.effects.enabled && c.effects.showHud) || preview) EffectsWidget.render(g, c, preview);
        if (c.waypoints.enabled || preview) WaypointsWidget.render(g, c, preview);
        if (c.sizeTimer.enabled || preview) SizeTimerWidget.render(g, c, preview);
        if (c.combatHud.enabled && c.combatHud.blastLeggings.enabled || preview) BlastLeggingsWidget.render(g, c, preview);
        if (!preview && c.waypoints.enabled) WorldWaypoints.render(g, c);
        if (renderedCombatLayout) {
            // These widgets deliberately paint after the ambient panels while PvP is active.
            g.nextStratum();
            renderCombatWidgets(g, c, snapshot, preview);
            if (c.armor.enabled || preview) ArmorWidget.render(g, c, preview);
        }
        if (editingEnabledOnly) renderMissingEnabled(g, c);
    }

    private static void renderCombatWidgets(GuiGraphicsExtractor g, ClientConfig c, CooldownTracker.Snapshot snapshot, boolean preview) {
        if (c.cooldowns.enabled || preview) {
            var items = snapshot.items();
            if (preview && items.isEmpty()) items = List.of(
                    new CooldownTracker.Entry(Identifier.withDefaultNamespace("ender_pearl"), new ItemStack(Items.ENDER_PEARL), HudStyle.tr("Эндер-жемчуг", "Ender Pearl"), 8.4, .65f, true),
                    new CooldownTracker.Entry(Identifier.withDefaultNamespace("golden_apple"), new ItemStack(Items.GOLDEN_APPLE), HudStyle.tr("Золотое яблоко", "Golden Apple"), 25, .4f, true));
            if (!items.isEmpty()) CooldownWidget.render(g, items, c);
        }
        if ((c.pvpTimerEnabled() && snapshot.pvp() != null) || preview) {
            var entry = snapshot.pvp();
            if (entry == null) entry = new CooldownTracker.Entry(Identifier.withDefaultNamespace("trident"), ItemStack.EMPTY, "PvP", 30, 1f, true);
            PvpWidget.render(g, entry, c);
        }
    }

    /** Empty editor anchors are explicitly labelled; actual data and controls above stay live. */
    private static void renderMissingEnabled(GuiGraphicsExtractor g, ClientConfig c) {
        for (var widget : HudWidgets.all(c)) {
            String key=widget.key();
            if (bounds.containsKey(key) || !enabled(key,c)) continue;
            if ("blastLeggings".equals(key)) { BlastLeggingsWidget.render(g, c, true); continue; }
            if ("pvp".equals(key)) {
                PvpWidget.render(g,new CooldownTracker.Entry(Identifier.withDefaultNamespace("trident"),
                        ItemStack.EMPTY,"PvP",Double.NaN,0,true),c);
                continue;
            }
            String title=widget.title();
            String message=HudStyle.tr(c,"Нет активных данных","No active data");
            String icon="modules";
            int width=156, height=44;
            ItemStack item=ItemStack.EMPTY;
            if ("cooldowns".equals(key)) {
                message=HudStyle.tr(c,"Нет активных перезарядок","No active cooldowns");
                icon="clock";
            } else if ("music".equals(key)) {
                message=HudStyle.tr(c,"Музыка не воспроизводится","No music playing");
                icon="music"; width=CombatHudModule.compactMusic(c)?190:214; height=CombatHudModule.compactMusic(c)?36:75;
            } else if ("notifications".equals(key)) {
                message=HudStyle.tr(c,"Нет новых уведомлений","No new notifications");
                icon="bell"; width=214; height=c.hudDetails?43:32;
            } else if ("effects".equals(key)) {
                message=HudStyle.tr(c,"Нет активных эффектов","No active effects");
                icon="effects"; width=c.effects.showNames?180:120;
            } else if (key.startsWith("armor")) {
                message=HudStyle.tr(c,"Нет экипированной брони","No armor equipped");
                icon="armor";
                if(key.startsWith("armor.")) {
                    width=c.armor.showNames?188:58; height=c.armor.showNames?36:45;
                    message="—";
                } else {
                    width="VERTICAL".equals(c.armor.orientation)?(c.armor.showNames?188:104):(c.armor.showNames?392:160);
                    height=(c.hudDetails?21:0)+("VERTICAL".equals(c.armor.orientation)?104:c.armor.showNames?61:45);
                }
            } else if (key.startsWith("itemCounter.")) {
                Identifier id=Identifier.tryParse(key.substring("itemCounter.".length()));
                if(id!=null) item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id)
                        .map(ItemStack::new).orElse(ItemStack.EMPTY);
                if(item.isEmpty()) continue;
                title=UiLanguage.text(item.getHoverName()); message="0";
                width=c.itemCounter.showNames?174:58; height=c.itemCounter.showNames?36:42;
            } else if ("itemCounter".equals(key)) {
                message=HudStyle.tr(c,"Выбранных предметов нет","Selected items are absent");
                width=174;
            } else if ("performance".equals(key)) {
                icon="performance";
                message=HudStyle.tr(c,"Показатели отключены","Metrics are hidden");
            } else if ("sizeTimer".equals(key)) {
                message=HudStyle.tr(c,"Размер обычный", "Normal size"); icon="clock"; width=180;
            } else if ("waypoints".equals(key)) {
                message=HudStyle.tr(c,"В этом измерении нет видимых меток","No visible waypoints in this dimension");
                width=190;
            }
            begin(g,key,widget.position(),widget.alignment(),widget.bottom(),width,height);
            try {
                // Empty-state labels remain legible with decorative HUD panels off.
                // HudInteraction adds their drag/resize handles only when hovered.
                if (c.background && c.hudDetails) HudStyle.surface(g,0,0,width,height,"music".equals(key)?14:8,c);
                int centerY=Math.max(2,(height-30)/2);
                if(!item.isEmpty()) g.item(item,6,centerY+6);
                else UiIcons.draw(g,icon,7,centerY+7,13,HudStyle.MUTED);
                int textX=width<100?24:28;
                HudStyle.strong(g,HudStyle.fitStrong(title,width-textX-6),textX,centerY+2,HudStyle.TEXT,c.textShadow);
                HudStyle.label(g,HudStyle.fitLabel(message,width-textX-6),textX,centerY+17,HudStyle.MUTED,c.textShadow);
            } finally { g.pose().popMatrix(); }
        }
    }

    private static boolean enabled(String key, ClientConfig c) {
        if(key.startsWith("performance.")) return c.performance.enabled;
        if(key.startsWith("watermark.")) return c.watermark.enabled;
        if(key.startsWith("armor")) return c.armor.enabled;
        if(key.startsWith("itemCounter")) return c.itemCounter.enabled;
        return switch(key) {
            case "blastLeggings" -> c.combatHud.enabled && c.combatHud.blastLeggings.enabled;
            case "cooldowns" -> c.cooldowns.enabled;
            case "pvp" -> c.pvpTimerEnabled();
            case "music" -> c.music.enabled;
            case "notifications" -> c.notifications.enabled || FeatureAlerts.enabled(c);
            case "effects" -> c.effects.enabled && c.effects.showHud;
            case "performance" -> c.performance.enabled;
            case "watermark" -> c.watermark.enabled;
            case "session" -> c.session.enabled;
            case "spectatorTimer" -> ru.bloodhelper.client.access.StaffAccess.active() && c.spectatorTimer.enabled;
            case "staffStats" -> ru.bloodhelper.client.access.StaffAccess.active() && c.staffStats.enabled;
            case "staffStatus" -> ru.bloodhelper.client.access.StaffAccess.active() && c.staffWorkspace.status;
            case "sizeTimer" -> c.sizeTimer.enabled;
            case "waypoints" -> c.waypoints.enabled && c.waypoints.showList && !ru.bloodhelper.client.modules.StreamerMode.hideCoordinates();
            default -> false;
        };
    }

    private static void resetMotion() {
        if (!motionActive) return;
        appeared.clear(); seen.clear(); combatMotion.reset(); renderedScales.clear();
        EffectsWidget.resetMotion(); CooldownWidget.resetMotion();
        HudStyle.resetMotion();
        MusicWidget.resetMotion();
        NotificationWidget.resetMotion();
        motionActive = false;
    }

    public static boolean clickMusic(double x, double y, int button) {
        return MusicWidget.click(x, y, button);
    }
    public static Bounds begin(GuiGraphicsExtractor g, String key, ClientConfig.HudPosition p, String align, boolean bottom, int w, int h) {
        HudStyle.beginWidget();
        var c = BloodHelperClient.config();
        if (renderedCombatLayout) {
            var pose = CombatHudModule.pose(key, p, align, bottom, c);
            p = pose.position; align = pose.alignment; bottom = pose.bottom;
        }
        var target = HudLayout.place(g.guiWidth(), g.guiHeight(), w, h, p.scale, p.x, p.y, align, bottom);
        if ("watermark".equals(key)) {
            target = HudDefaultStack.watermark(c, renderedCombatLayout, target,
                    MusicWidget.reservedPlacement(c, g.guiWidth(), g.guiHeight()), g.guiHeight());
        } else if ("music".equals(key)) {
            var watermark = bounds.get("watermark");
            target = HudDefaultStack.music(c, renderedCombatLayout,
                    target, watermark == null ? -1 : watermark.y() + watermark.height(), g.guiHeight());
        }
        target = AdaptiveHudLayout.place(c.hudEditor, key, renderedCombatLayout, p, align, bottom, target, g.guiWidth(), g.guiHeight());
        long now=System.nanoTime();
        boolean editing=Minecraft.getInstance().gui.screen() instanceof ru.bloodhelper.client.gui.HudEditorScreen
                || BloodHelperClient.isChatHudEditing();
        var placement = combatMotion.place(key, target, w, h, g.guiWidth(), g.guiHeight(),
                renderedCombatLayout, editing, c.animations, now);
        renderedScales.put(key, placement.scale());
        Long previous=seen.put(key,now);
        if(previous==null || now-previous>500_000_000L) appeared.put(key,now);
        double enter=Math.clamp((now-appeared.getOrDefault(key,now))/(RenderQuality.animationMillis(160)*1_000_000.0),0,1);
        int slide=BloodHelperClient.config().animations&&!editing?(int)Math.round(5*Math.pow(1-enter,3)):0;
        int drawY=Math.clamp(placement.y()+slide,0,Math.max(0,g.guiHeight()-placement.height()));
        Bounds result = new Bounds(placement.x(), drawY, placement.width(), placement.height());
        if (Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen) {
            var area = (ru.bloodhelper.client.mixin.ContainerBoundsAccessor)screen;
            // Creative tabs and the recipe book also occupy space around the inventory.
            int pad = screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen ? 30 : 8;
            if (result.x() < area.bloodhelper$left() + area.bloodhelper$width() + pad
                    && result.x() + result.width() > area.bloodhelper$left() - pad
                    && result.y() < area.bloodhelper$top() + area.bloodhelper$height() + pad
                    && result.y() + result.height() > area.bloodhelper$top() - pad) {
                result = new Bounds(-10000, -10000, result.width(), result.height());
            }
        }
        bounds.put(key, result);
        g.pose().pushMatrix();
        g.pose().translate(result.x(), result.y());
        g.pose().scale((float)placement.scale(), (float)placement.scale());
        return result;
    }
}
