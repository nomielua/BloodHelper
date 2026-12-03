package ru.bloodhelper.client.hud;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ru.bloodhelper.client.config.ClientConfig;
import static org.junit.jupiter.api.Assertions.*;

class HudRenderPlanTest {
    private static void disable(Object object, Set<Object> seen) throws Exception {
        if (object == null || !object.getClass().getName().startsWith("ru.bloodhelper.client.config.") || !seen.add(object)) return;
        for (var f : object.getClass().getFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType() == boolean.class) f.setBoolean(object, false);
            else if (!f.getType().isPrimitive()) disable(f.get(object), seen);
        }
    }
    private static ClientConfig off() throws Exception {
        var c = new ClientConfig(); disable(c, Collections.newSetFromMap(new IdentityHashMap<>())); return c;
    }
    static Stream<Consumer<ClientConfig>> widgets() {
        return Stream.of(c -> c.cooldowns.enabled=true, c -> {c.combatHud.enabled=true;c.pvp.enabled=true;},
                c -> c.watermark.enabled=true, c -> c.music.enabled=true, c -> c.armor.enabled=true,
                c -> c.itemCounter.enabled=true, c -> c.generalHud.enabled=true, c -> c.comboCounter.enabled=true,
                c -> c.performance.enabled=true, c -> c.session.enabled=true, c -> c.notifications.enabled=true,
                c -> {c.effects.enabled=true;c.effects.showHud=true;}, c -> c.waypoints.enabled=true,
                c -> c.sizeTimer.enabled=true, c -> {c.combatHud.enabled=true;c.combatHud.blastLeggings.enabled=true;},
                c -> c.spectatorTimer.enabled=true,
                c -> {c.chatMentions.enabled=true;c.chatMentions.notification=true;},
                c -> {c.chatViolations.enabled=true;c.chatViolations.notification=true;},
                c -> {c.cooldownReady.enabled=true;c.cooldownReady.notify=true;});
    }
    @Test void disabledHudKeepsVanillaCacheForEveryMaterial() throws Exception {
        var c=off();
        for (String material: List.of("MATTE","OUTLINE","LIQUID_GLASS")) {
            c.surfaceStyle=material;
            assertFalse(HudRenderPlan.hasWidgets(c)); assertFalse(HudRenderPlan.requiresLiveHud(c));
        }
    }
    @ParameterizedTest @MethodSource("widgets")
    void individualWidgetsAndFeatureAlertsKeepTheirRendering(Consumer<ClientConfig> enable) throws Exception {
        var c=off(); c.surfaceStyle="LIQUID_GLASS"; enable.accept(c);
        assertTrue(HudRenderPlan.hasWidgets(c)); assertTrue(HudRenderPlan.requiresLiveHud(c));
        c.simpleHud=true; assertTrue(HudRenderPlan.hasWidgets(c)); assertFalse(HudRenderPlan.requiresLiveHud(c));
        c.simpleHud=false; c.surfaceStyle="MATTE"; assertFalse(HudRenderPlan.requiresLiveHud(c));
    }
    @Test void parentSwitchesAndFullGuiAreIndependent() throws Exception {
        var c=off(); c.surfaceStyle="LIQUID_GLASS"; c.pvp.enabled=true;c.effects.showHud=true;c.combatHud.blastLeggings.enabled=true;
        assertFalse(HudRenderPlan.hasWidgets(c));
        c.reglassEnabled=true; assertFalse(HudRenderPlan.requiresLiveHud(c));
        c.reglassFullGui=true; assertTrue(HudRenderPlan.requiresLiveHud(c));
        c.reglassEnabled=false; assertFalse(HudRenderPlan.requiresLiveHud(c));
    }
}
