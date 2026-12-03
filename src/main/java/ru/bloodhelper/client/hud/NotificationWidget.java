package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.gui.UiIcons;
import ru.bloodhelper.client.modules.CooldownReadyModule;

/** Notice lifetimes remain owned by AlertTracker; only the disappearing visual is retained briefly. */
public final class NotificationWidget {
    private static final long TRANSITION_MS = 160;
    private static final Map<String, VisualNotice> visuals = new LinkedHashMap<>();
    private static long lastFrameAt;
    private static Object world, configuration;
    private static String language;

    private static final class VisualNotice {
        AlertTracker.Notice notice;
        long removedAt = -1;
        double removedVisibility = 1;
        VisualNotice(AlertTracker.Notice notice) { this.notice = notice; }
        double visibility(long now) {
            return removedAt < 0 ? ease((now - notice.createdAt()) / (double)TRANSITION_MS)
                    : removedVisibility * (1 - ease((now - removedAt) / (double)TRANSITION_MS));
        }
    }
    private record DisplayNotice(AlertTracker.Notice notice, double visibility) {}
    private NotificationWidget() {}

    public static void resetMotion() {
        visuals.clear();
        lastFrameAt = 0;
        world = configuration = null;
        language = null;
    }

    public static void render(GuiGraphicsExtractor g, ClientConfig config, boolean preview) {
        var settings = config.notifications;
        if (!settings.enabled && !FeatureAlerts.enabled(config) && !preview) { resetMotion(); return; }
        long now = Notifications.now();
        var currentWorld = Minecraft.getInstance().level;
        if (preview || world != currentWorld || configuration != config || !config.language.equals(language)
                || now < lastFrameAt || now - lastFrameAt > 500) resetMotion();
        world = currentWorld;
        configuration = config;
        language = config.language;
        lastFrameAt = now;
        List<AlertTracker.Notice> notices;
        if (preview) notices = examples(config);
        else {
            var combined = new ArrayList<AlertTracker.Notice>();
            if (settings.enabled) combined.addAll(Notifications.snapshot());
            combined.addAll(FeatureAlerts.snapshot());
            combined.sort(java.util.Comparator.comparingLong(AlertTracker.Notice::createdAt));
            notices = combined;
            // Privacy/module switches remove existing visual copies immediately, without a fade.
            visuals.values().removeIf(v -> !FeatureAlerts.displayAllowed(v.notice.key(), config));
        }
        List<AlertTracker.Notice> selected = NotificationPolicy.select(notices, settings.maxVisible, config.language);
        List<DisplayNotice> displayed = new ArrayList<>();
        if (preview || !config.animations) {
            visuals.clear();
            for (var notice : selected) displayed.add(new DisplayNotice(notice, 1));
        } else {
            var keys = new java.util.HashSet<String>();
            for (var notice : selected) {
                String key = notice.key() + ":" + notice.createdAt();
                keys.add(key);
                VisualNotice visual = visuals.computeIfAbsent(key, ignored -> new VisualNotice(notice));
                visual.notice = notice;
            }
            for (var entry : visuals.entrySet()) {
                var visual = entry.getValue();
                if (!keys.contains(entry.getKey()) && visual.removedAt < 0) {
                    visual.removedVisibility = visual.visibility(now);
                    visual.removedAt = now;
                }
            }
            visuals.values().removeIf(visual -> visual.removedAt >= 0 && now - visual.removedAt >= TRANSITION_MS);
            // A burst can replace every live notice. Retain at most one outgoing generation.
            while (visuals.size() > 8) visuals.remove(visuals.keySet().iterator().next());
            for (var visual : visuals.values()) displayed.add(new DisplayNotice(visual.notice, visual.visibility(now)));
            displayed.sort(java.util.Comparator.comparingInt((DisplayNotice v) -> NotificationPolicy.priority(v.notice)).reversed());
        }
        if (displayed.isEmpty()) return;
        var cards = new ArrayList<NotificationCardLayout.Card>(displayed.size());
        for (var display : displayed) cards.add(NotificationCardLayout.card(display.notice, config.hudTitle("notifications"),
                HudStyle.strongWidth(NotificationCardLayout.line(display.notice)),
                display.visibility));
        var stack = NotificationCardLayout.stack(cards, "CENTER", NotificationCardLayout.WIDTH);
        if (stack.height() < 1) return;
        HudRenderer.begin(g, "notifications", settings.position, settings.alignment, settings.bottom, stack.width(), stack.height());
        try {
            for (int index = 0; index < displayed.size(); index++) {
                var display = displayed.get(index);
                var placement = stack.cards().get(index);
                var notice = display.notice;
                double visibility = display.visibility;
                if (placement.clipHeight() <= 0) continue;
                int cardHeight = placement.height();
                int opacity = (int)(255 * visibility);
                int inset = placement.inset();
                g.pose().pushMatrix();
                g.pose().translate(placement.x() + inset * .5f, placement.y());
                g.enableScissor(0, 0, placement.width() - inset, placement.clipHeight());
                try {
                    int width = placement.width() - inset;
                    if (settings.background) HudStyle.surface(g, 0, 0, width, cardHeight, 4, config, visibility);
                    drawIcon(g, notice, preview, config, opacity);
                    HudStyle.strong(g, HudStyle.fitStrong(NotificationCardLayout.line(notice),
                                    width - NotificationCardLayout.ITEM_TEXT_X - 7),
                            NotificationCardLayout.ITEM_TEXT_X, 5, UiDraw.alpha(HudStyle.TEXT, opacity), settings.shadow);
                } finally {
                    g.disableScissor();
                    g.pose().popMatrix();
                }
            }
        } finally { g.pose().popMatrix(); }
    }

    private static void drawIcon(GuiGraphicsExtractor g, AlertTracker.Notice notice, boolean preview, ClientConfig config, int opacity) {
        // Recent versions bind item components only after joining a world. Menu previews use UI icons.
        if ((preview || notice.key().startsWith("test:")) && Minecraft.getInstance().level == null) {
            String icon = notice.icon() == null ? "info" : notice.icon().startsWith("effect:") ? "effects"
                    : notice.icon().startsWith("item:") ? (notice.key().contains("armor") ? "armor" : "items")
                    : notice.icon().startsWith("cooldown:") ? "check" : notice.icon();
            UiIcons.draw(g, icon, 5, 3, 14, UiDraw.alpha(config.accent, opacity));
            return;
        }
        String itemId = NotificationCardLayout.itemId(notice);
        if (!itemId.isEmpty()) {
            var item = Notifications.itemIcon(itemId, preview || notice.key().startsWith("test:"));
            if (!item.isEmpty()) { g.item(item, 4, 2); return; }
        }
        String group = NotificationCardLayout.payloadId(notice.icon(), "cooldown:");
        if (!group.isEmpty()) {
            var item = CooldownReadyModule.observedIcon(group);
            if (!item.isEmpty()) { g.item(item, 4, 2); return; }
        }
        String effectId = NotificationCardLayout.payloadId(notice.icon(), "effect:");
        if (!effectId.isEmpty()) {
            var effect = BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(effectId));
            if (effect.isPresent()) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, net.minecraft.client.gui.Hud.getMobEffectSprite(effect.get()), 5, 3, 14, 14);
                return;
            }
        }
        String icon = !group.isEmpty() ? "check" : !effectId.isEmpty() ? "effects"
                : !itemId.isEmpty() ? "items" : notice.icon();
        UiIcons.draw(g, icon == null ? "info" : icon, 5, 3, 14, UiDraw.alpha(config.accent, opacity));
    }

    private static double ease(double amount) {
        double t = Math.clamp(amount, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static List<AlertTracker.Notice> examples(ClientConfig config) {
        boolean ru = "ru".equals(config.language);
        return List.of(
                new AlertTracker.Notice("preview:armor", ru ? "Алмазный нагрудник" : "Diamond Chestplate", ru ? "осталось 18%" : "remaining 18%", "item:minecraft:diamond_chestplate", 0, 4000),
                NotificationCardLayout.itemExample(config.language, "preview:"),
                new AlertTracker.Notice("preview:effect", ru ? "Скорость" : "Speed", ru ? "выдано на 10с" : "granted for 10s", "effect:minecraft:speed", 0, 4000));
    }
}
