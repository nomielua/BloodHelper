package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.storage.LevelResource;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ConfigStore;
import ru.bloodhelper.client.config.WaypointSettings;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Local named places, never entities. Scope is resolved once per connection, not per frame. */
public final class WaypointsModule {
    private static KeyMapping mark, quickMark;
    public record Ping(double x, double y, double z, String scope, String dimension, long expiresAt) {}
    private static Ping ping;
    private static Object connection;
    private static String scope = "";
    private static String previousDimension = "";
    private static List<WaypointSettings.Entry> visible = List.of();
    private static int ticks;
    private static boolean dirty = true;
    private static Object previousSettings;
    private WaypointsModule() {}

    public static void register(KeyMapping.Category category) {
        mark = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.waypoint",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        quickMark = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper.quick_ping",
                InputConstants.Type.KEYBOARD, com.mojang.blaze3d.platform.InputConstants.KEY_G, category));
    }
    public static String pingKeyName() { return quickMark == null || quickMark.isUnbound() ? "None" : quickMark.getTranslatedKeyMessage().getString(); }
    public static String keyName() { return mark == null || mark.isUnbound() ? "None" : mark.getTranslatedKeyMessage().getString(); }

    public static void tick(Minecraft client) {
        boolean pressed = false, pingPressed = false;
        if (mark != null) while (mark.consumeClick()) pressed = true;
        if (quickMark != null) while (quickMark.consumeClick()) pingPressed = true;
        updateScope(client);
        var settings = BloodHelperClient.config().waypoints;
        String dimension = dimension(client);
        if (!dimension.equals(previousDimension)) { dirty = true; previousDimension = dimension; }
        if (previousSettings != settings) { dirty = true; previousSettings = settings; }
        if (!settings.enabled || client.player == null || client.level == null || scope.isEmpty()) {
            visible = List.of(); ping = null; dirty = true; return;
        }
        if (pressed && client.gui.screen() == null) createAtPlayer(null);
        if (pingPressed && settings.quickPing && client.gui.screen() == null && !client.player.isSpectator()) markLookedBlock(client);
        if (ping != null && (System.nanoTime() >= ping.expiresAt() || !scope.equals(ping.scope())
                || !dimension.equals(ping.dimension()) || !settings.quickPing)) ping = null;
        if (!dirty && ++ticks % 4 != 0) return;
        dirty = false;
        var player = client.player;
        visible = settings.entries.stream().filter(e -> e.visible && WaypointMath.matches(e, scope, dimension))
                .sorted(Comparator.comparingDouble(e -> WaypointMath.distance(player.getX(), player.getY(), player.getZ(), e)))
                .limit(settings.maxVisible).map(WaypointSettings.Entry::copy).toList();
    }

    private static void updateScope(Minecraft client) {
        Object next = client.getConnection();
        if (next == connection) return;
        connection = next; visible = List.of(); ping = null; dirty = true; scope = "";
        if (next == null) return;
        if (client.getSingleplayerServer() != null) scope = WaypointMath.scope("local",
                client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString());
        else if (client.getCurrentServer() != null) scope = WaypointMath.remoteScope(client.getCurrentServer().ip);
        // Unidentified transports are deliberately isolated per connection, never mixed together.
        else scope = WaypointMath.scope("session", UUID.randomUUID().toString());
    }

    public static String currentScope() { updateScope(Minecraft.getInstance()); return scope; }
    public static String currentDimension() { return dimension(Minecraft.getInstance()); }
    private static String dimension(Minecraft client) {
        return client.level == null ? "" : client.level.dimension().identifier().toString();
    }
    public static List<WaypointSettings.Entry> visible() {
        var client = Minecraft.getInstance();
        if (connection != client.getConnection() || visible.isEmpty()
                || !WaypointMath.matches(visible.getFirst(), scope, dimension(client))) return List.of();
        return visible;
    }
    public static List<WaypointSettings.Entry> currentEntries() {
        String active = currentScope();
        return BloodHelperClient.config().waypoints.entries.stream().filter(e -> !active.isEmpty() && active.equals(e.scope)).toList();
    }
    public static void changed() { dirty = true; ConfigStore.requestSave(); }
    public static void openScreen(Screen parent) { Minecraft.getInstance().gui.setScreen(new WaypointScreen(parent)); }

    public static boolean editSaved(String id,String entryScope,Screen parent) {
        if (!entryScope.equals(currentScope())) return false;
        for(var entry:currentEntries()) if(entry.id.equals(id)) {
            var mc=Minecraft.getInstance(); mc.gui.setScreen(new WaypointEditScreen(parent,entry,false)); return true;
        }
        return false;
    }
    public static boolean removeSaved(String id,String entryScope) {
        if (!entryScope.equals(currentScope())) return false;
        boolean removed=BloodHelperClient.config().waypoints.entries.removeIf(e->e.id.equals(id)&&e.scope.equals(entryScope));
        if(removed)changed();return removed;
    }

    public static void createAtPlayer(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || currentScope().isEmpty()) return;
        var pos = client.player.blockPosition();
        WaypointSettings.Entry entry = new WaypointSettings.Entry();
        entry.name = tr("Новая метка", "New waypoint"); entry.scope = scope;
        entry.dimension = currentDimension(); entry.x = pos.getX(); entry.y = pos.getY(); entry.z = pos.getZ();
        entry.color = BloodHelperClient.config().accent | 0xFF000000;
        client.gui.setScreen(new WaypointEditScreen(parent, entry, true));
    }

    public static Ping ping() {
        var mc = Minecraft.getInstance();
        var settings = BloodHelperClient.config().waypoints;
        return settings.enabled && settings.quickPing && connection == mc.getConnection() && mc.player != null
                && ping != null && System.nanoTime() < ping.expiresAt() && ping.scope().equals(currentScope())
                && ping.dimension().equals(dimension(mc)) ? ping : null;
    }
    public static double pingSeconds() { Ping current = ping(); return current == null ? 0 : Math.max(0, (current.expiresAt() - System.nanoTime()) / 1_000_000_000.0); }
    public static void reset() {
        connection = null; scope = previousDimension = ""; visible = List.of(); ping = null; dirty = true;
        ru.bloodhelper.client.hud.WorldWaypoints.reset();
    }
    /** Block raycast only. Never selects or follows players or sends a packet/chat message. */
    public static void markLookedBlock(Minecraft client) {
        var settings = BloodHelperClient.config().waypoints;
        if (!settings.enabled || !settings.quickPing || client.player == null || client.level == null
                || client.gui.screen() != null || currentScope().isEmpty()) return;
        var camera = client.gameRenderer.mainCamera();
        var origin = camera.position();
        var forward = new org.joml.Vector3f(0, 0, -1).rotate(camera.rotation());
        var target = origin.add(forward.x * 160, forward.y * 160, forward.z * 160);
        var hit = client.level.clip(new net.minecraft.world.level.ClipContext(origin, target,
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, client.player));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !client.level.hasChunkAt(hit.getBlockPos())) return;
        var pos = hit.getBlockPos();
        if (client.player.isShiftKeyDown()) {
            var entry = new WaypointSettings.Entry();
            entry.name = tr("Новая метка", "New waypoint"); entry.scope = scope; entry.dimension = dimension(client);
            entry.x = pos.getX(); entry.y = pos.getY(); entry.z = pos.getZ(); entry.color = BloodHelperClient.config().accent | 0xFF000000;
            client.gui.setScreen(new WaypointEditScreen(null, entry, true)); return;
        }
        double x = pos.getX() + .5, y = pos.getY() + 1.15, z = pos.getZ() + .5;
        if (ping() != null && ping.x() == x && ping.y() == y && ping.z() == z) { ping = null; return; }
        ping = new Ping(x, y, z, scope, dimension(client), System.nanoTime() + Math.clamp(settings.pingSeconds, 3, 120) * 1_000_000_000L);
    }

    /** DeathRecap owns connection validity; no saved coordinates are reattached to another server. */
    public static boolean canMarkDeath(DeathRecapModule.Snapshot snapshot) {
        return BloodHelperClient.config().waypoints.enabled && snapshot != null
                && DeathRecapModule.isCurrentConnection(snapshot) && !currentScope().isEmpty()
                && BloodHelperClient.config().waypoints.entries.size() < WaypointSettings.LIMIT;
    }
    public static void markDeath(DeathRecapModule.Snapshot snapshot, Screen parent) {
        if (!canMarkDeath(snapshot)) return;
        WaypointSettings.Entry entry = new WaypointSettings.Entry();
        entry.name = tr("Место смерти", "Death location"); entry.scope = currentScope();
        entry.dimension = snapshot.dimension(); entry.x = snapshot.x(); entry.y = snapshot.y(); entry.z = snapshot.z();
        entry.color = 0xFFF27679;
        if (save(entry, true)) openScreen(parent);
    }

    static boolean save(WaypointSettings.Entry entry, boolean create) {
        var settings = BloodHelperClient.config().waypoints;
        if (entry == null || !entry.scope.equals(currentScope()) || !WaypointSettings.validCoordinates(entry.x, entry.y, entry.z)) return false;
        if (create) {
            if (settings.entries.size() >= WaypointSettings.LIMIT) return false;
            settings.entries.add(entry.copy());
        } else {
            boolean replaced = false;
            for (int i = 0; i < settings.entries.size(); i++) if (settings.entries.get(i).id.equals(entry.id)
                    && settings.entries.get(i).scope.equals(entry.scope)) {
                settings.entries.set(i, entry.copy()); replaced = true; break;
            }
            if (!replaced) return false;
        }
        changed(); return true;
    }
}
