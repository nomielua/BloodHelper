package ru.bloodhelper.client.visuals;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.UiDraw;

/** Single module owns all transient state; no state crosses a world or an enable cycle. */
public final class LegendaryVisuals {
    private static Object level;
    private LegendaryVisuals() {}
    public static void register() {
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_EXTRACTION.register(context->extract());
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_MAIN.register(context->{
            if(visible())WorldOverlay.drawWorld();else WorldGeometry.clearCounters();
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc->WorldGeometry.close());
        ClientEntityEvents.ENTITY_LOAD.register((entity,world)->AbilityTracker.onEntityLoad(entity));
        ClientEntityEvents.ENTITY_UNLOAD.register((entity,world)->AbilityTracker.onEntityUnload(entity));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,Identifier.fromNamespaceAndPath("bloodhelper","legendary_visuals"),
                (g,d)->{if(visible())WorldOverlay.drawLabels(g);else WorldOverlay.begin();});
    }
    public static void reset() {TrailTracker.reset();ZoneTracker.reset();AbilityTracker.reset();LootHighlight.reset();OrbitalTracker.reset();WorldOverlay.extract();level=null;}
    public static void tick(Minecraft mc) {
        if(!BloodHelperClient.config().legendaryVisualsEnabled()||mc.player==null||mc.level==null){reset();return;}
        if(level!=mc.level){reset();level=mc.level;}
        TrailTracker.tick(mc);ZoneTracker.tick(mc);AbilityTracker.tick(mc);LootHighlight.tick(mc);OrbitalTracker.tick(mc);
    }
    private static boolean visible() {
        var mc=Minecraft.getInstance();
        return BloodHelperClient.config().legendaryVisualsEnabled()&&mc.level==level&&mc.player!=null&&mc.gui.screen()==null&&!mc.gui.hud.isHidden();
    }
    private static void extract() {
        WorldOverlay.extract();if(!visible())return;
        var mc=Minecraft.getInstance();var s=BloodHelperClient.config().legendaryVisuals;
        float partial=mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        // Loot first, so it remains discoverable even during a dense fight.
        LootHighlight.extract(partial);
        if(!s.trails)return;
        OrbitalTracker.extract();
        long now=System.nanoTime()/1_000_000L;
        for(var t:TrailTracker.TRAILS) {
            if(t.points.isEmpty() || t.points.stream().allMatch(p->p.distanceToSqr(mc.player.position())>s.distance*s.distance))continue;
            if(!(t.self?s.self:s.others)||!(t.kind==TrailTracker.Kind.KATANA?s.katana:s.mace))continue;
            int color=t.kind==TrailTracker.Kind.KATANA?s.katanaColor:s.maceColor;
            double fade=t.fadeAt==0?Math.clamp((now-t.start)/180.0,0,1):Math.max(0,1-(now-t.fadeAt)/700.0);
            color=UiDraw.alpha(color,(int)(220*fade));
            for(int i=1;i<t.points.size();i++) WorldOverlay.line(t.points.get(i-1),t.points.get(i),color,1.5f);
            if(s.names&&!t.points.isEmpty())WorldOverlay.label(t.points.getLast().add(0,.4,0),t.itemName(),color);
        }
        for(var z:ZoneTracker.ZONES) {
            if(z.center.distanceToSqr(mc.player.position())>s.distance*s.distance)continue;
            if(!(z.self?s.self:s.others)||!(z.kind==ZoneTracker.Kind.STAFF?s.staff:s.sculk))continue;
            int color=z.kind==ZoneTracker.Kind.STAFF?s.staffColor:s.sculkColor;
            double fade=z.fadeAt==0?Math.clamp((now-z.start)/200.0,0,1):Math.max(0,1-(now-z.fadeAt)/700.0);
            color=UiDraw.alpha(color,(int)(210*fade));
            WorldOverlay.ring(z.center.add(0,.055,0),z.radius,color);
            if(z.from!=null)WorldOverlay.line(z.from,z.center,color,1);
            if(s.names)WorldOverlay.label(z.center.add(0,.6,0),z.itemName(),color);
        }
        for(var m:AbilityTracker.MARKS) {
            boolean self=m.name().equals(mc.player.getName().getString());
            if(!(self?s.self:s.others) || m.box().getCenter().distanceToSqr(mc.player.position())>s.distance*s.distance)continue;
            if(!(m.kind()==AbilityTracker.Kind.BLADE?s.shadow:s.timeBow))continue;
            int color=m.kind()==AbilityTracker.Kind.BLADE?s.shadowColor:s.timeBowColor;
            double fade=Math.min(Math.clamp((now-m.start())/180.0,0,1),Math.clamp(m.remaining(now)/.5,0,1));
            color=UiDraw.alpha(color,(int)(200*fade));
            WorldOverlay.box(m.box(),color);
            if(s.names)WorldOverlay.label(m.box().getCenter().add(0,1.1,0),
                    (m.kind()==AbilityTracker.Kind.BLADE?"Теневой клинок":"Лук времени")+" · ≈"+(int)Math.ceil(m.remaining(now))+" с",color);
        }
    }
}
