package ru.bloodhelper.client.hud;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiLanguage;

/** Watches only the local player's already received inventory and effect state. */
public final class Notifications {
    private static final AlertTracker tracker = new AlertTracker();
    private static final AlertTracker tests = new AlertTracker();
    private static final EffectNoticeTracker effectChanges = new EffectNoticeTracker();
    // Selected items, armor and recently removed selections/outgoing notices. Keep the
    // observed model components even when the last item has just been consumed.
    private static final Map<String, ItemStack> itemIcons = new LinkedHashMap<>(16, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, ItemStack> entry) { return size() > 32; }
    };
    private static Object worldIdentity, playerIdentity, connectionIdentity, configIdentity, settingsIdentity;
    private static long lastSoundAt = Long.MIN_VALUE;
    private static int warmupTicks;
    private static boolean watchingEffects;
    private static ru.bloodhelper.client.config.NotificationSoundSettings.Event pendingSound = ru.bloodhelper.client.config.NotificationSoundSettings.Event.INVENTORY;

    private Notifications() {}
    static long now() { return System.nanoTime() / 1_000_000L; }

    public static void tick(Minecraft mc, ClientConfig config) {
        if (!config.notifications.enabled) { clear(); return; }
        if (mc.player == null || mc.level == null) { clearObserved(); return; }
        if (!mc.player.isAlive()) { clear(); return; }
        if (worldIdentity != mc.level || playerIdentity != mc.player || connectionIdentity != mc.getConnection()
                || configIdentity != config || settingsIdentity != config.notifications) {
            clearObserved();
            worldIdentity = mc.level;
            playerIdentity = mc.player;
            connectionIdentity = mc.getConnection();
            configIdentity = config;
            settingsIdentity = config.notifications;
            // Inventory/effect packets can arrive on consecutive ticks when entering a world.
            warmupTicks = 20;
        }
        boolean warmingUp = warmupTicks > 0;
        if (warmingUp) warmupTicks--;
        long now = now();
        var settings = config.notifications;
        tracker.expire(now, NotificationPolicy.MAX_PENDING);
        Set<String> present = new HashSet<>();
        boolean newNotice = false;
        var inventory = settings.armorWarnings || settings.itemWarnings ? InventorySnapshot.capture() : null;

        if (settings.armorWarnings) {
            for (var piece : inventory.armor()) {
                var durability = piece.durability();
                if (!durability.damageable()) continue;
                String key = "armor:" + piece.slot() + ":" + piece.id() + ":" + durability.maximum();
                present.add(key);
                double percent = durability.remaining() * 100.0 / durability.maximum();
                boolean crossed = tracker.observe(key, percent, config.armor.warnPercent);
                if (crossed && !warmingUp) {
                    itemIcons.put(piece.id(), piece.item());
                    String body = tr(config, "осталось ", "remaining ") + durability.percent() + "%";
                    newNotice |= push(config, key, piece.displayName(), body, "item:" + piece.id(), now);
                }
            }
        }

        if (settings.itemWarnings) {
            for (String id : config.itemCounter.items) {
                String key = "item:" + id;
                present.add(key);
                ItemStack observedIcon = inventory.icons().get(id);
                if (observedIcon != null && !observedIcon.isEmpty()) itemIcons.put(id, observedIcon);
                int count = inventory.count(id);
                boolean crossed = tracker.observe(key, count, config.itemCounter.lowCount);
                if (crossed && !warmingUp) {
                    String body = NotificationCardLayout.itemBody(count, config.language);
                    newNotice |= push(config, key, "", body, "item:" + id, now);
                }
            }
        }

        if (settings.effectWarnings) {
            Set<String> activeEffects = new HashSet<>();
            for (var effect : mc.player.getActiveEffects()) {
                if ((!effect.isInfiniteDuration() && effect.getDuration() <= 0)
                        || !effect.getEffect().value().isBeneficial()) continue;
                String id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).toString();
                String key = "effect:" + id;
                activeEffects.add(id);
                String name = UiLanguage.text(effect.getEffect().value().getDisplayName())
                        + (effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "");
                var change = effectChanges.observe(id, effect.getDuration(), effect.getAmplifier(),
                        effect.isInfiniteDuration(), warmingUp || !watchingEffects);
                if (effect.isInfiniteDuration() || effect.getDuration() > settings.effectSeconds * 20)
                    tracker.dismiss(key + ":expires");
                if (settings.effectUpdates && change != EffectNoticeTracker.Change.NONE) {
                    newNotice |= push(config, key + ":granted", name,
                            EffectNoticeTracker.body(change, effect.getDuration(), effect.isInfiniteDuration(), config.language),
                            "effect:" + id, now);
                }
                if (!effect.isInfiniteDuration()) {
                    present.add(key);
                    boolean crossed = tracker.observe(key, effect.getDuration(), settings.effectSeconds * 20.0);
                    if (crossed && !warmingUp) {
                        String body = tr(config, "осталось ", "remaining ")
                                + Math.max(1L, ((long)effect.getDuration() + 19) / 20) + tr(config, " с", " s");
                        newNotice |= push(config, key + ":expires", name, body, "effect:" + id, now);
                    }
                }
            }
            effectChanges.retain(activeEffects);
            watchingEffects = true;
        } else { effectChanges.clear(); watchingEffects = false; }

        tracker.retainObservations(present);
        if (newNotice) playSound(mc, config, now);
    }

    private static boolean push(ClientConfig config, String key, String title, String body, String icon, long now) {
        boolean added = tracker.push(key, title, body, icon, now, config.notifications.durationSeconds * 1000L,
                NotificationPolicy.MAX_PENDING);
        if (added) NotificationInbox.record("BloodHelper",title,body);
        if (added) pendingSound = key.startsWith("armor:") ? ru.bloodhelper.client.config.NotificationSoundSettings.Event.ARMOR
                : key.startsWith("item:") ? ru.bloodhelper.client.config.NotificationSoundSettings.Event.ITEM
                : key.startsWith("effect:") ? ru.bloodhelper.client.config.NotificationSoundSettings.Event.EFFECT
                : ru.bloodhelper.client.config.NotificationSoundSettings.Event.INVENTORY;
        return added;
    }

    private static void playSound(Minecraft mc, ClientConfig config, long now) {
        if (!config.notifications.sound || (lastSoundAt != Long.MIN_VALUE && now - lastSoundAt < 1500)) return;
        lastSoundAt = now;
        NotificationSounds.play(mc, pendingSound, .85f, .18f);
    }

    /** Explicit GUI test uses its own short-lived card, also available from the title-screen menu. */
    public static void testNotification(ClientConfig config) {
        if (!config.notifications.enabled) return;
        long now = now();
        var example = config.notifications.itemWarnings ? NotificationCardLayout.itemExample(config.language, "test:")
                : new AlertTracker.Notice("test", tr(config, "Уведомления", "Notifications"),
                        tr(config, "Так будут выглядеть уведомления", "This is how notifications will appear"), "info", 0, 0);
        pendingSound = ru.bloodhelper.client.config.NotificationSoundSettings.Event.INVENTORY;
        if (tests.push(example.key(), example.title(), example.body(), example.icon(), now, config.notifications.durationSeconds * 1000L, 1))
            playSound(Minecraft.getInstance(), config, now);
    }

    /** Real item rendering respects the current resource pack; never substitute a UI asset. */
    static ItemStack itemIcon(String id, boolean example) {
        if (!example) {
            ItemStack observed = itemIcons.get(id);
            if (observed != null && !observed.isEmpty()) return observed;
        }
        Identifier identifier = Identifier.tryParse(id);
        return identifier == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(identifier)
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    public static List<AlertTracker.Notice> snapshot() {
        if(NotificationInbox.snoozed()) return List.of();
        long now = now();
        var result = new java.util.ArrayList<>(tracker.snapshot(now)); result.addAll(tests.snapshot(now));
        return List.copyOf(result);
    }

    public static void clear() { clearObserved(); tests.clear(); }
    private static void clearObserved() {
        tracker.clear();
        effectChanges.clear();
        watchingEffects = false;
        itemIcons.clear();
        worldIdentity = playerIdentity = connectionIdentity = configIdentity = settingsIdentity = null;
        warmupTicks = 0;
        lastSoundAt = Long.MIN_VALUE;
    }

    private static String tr(ClientConfig c, String ru, String en) { return "ru".equals(c.language) ? ru : en; }
}
