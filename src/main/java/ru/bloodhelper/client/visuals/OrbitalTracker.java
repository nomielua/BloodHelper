package ru.bloodhelper.client.visuals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.LegendarySizeModule;

/** Own ordinary right-click only. Shift+right-click is the server's separate nuke ability. */
public final class OrbitalTracker {
    public record Strike(Vec3 center,long started,double radius) {}
    private static final List<Strike> strikes=new ArrayList<>();
    private static Vec3 preview,pending;
    private static ItemStack pendingItem=ItemStack.EMPTY;
    private static long pendingAt;
    private static Object world;
    private OrbitalTracker() {}
    public static boolean cannon(ItemStack stack){return "orbital_nuke".equals(LegendarySizeModule.identify(stack));}
    private static boolean enabled(){var s=BloodHelperClient.config().legendaryVisuals;return ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled()&&s.trails&&s.self&&s.orbital;}
    public static void reset(){preview=pending=null;pendingItem=ItemStack.EMPTY;pendingAt=0;strikes.clear();world=null;}
    public static void onUse(Player player,InteractionHand hand) {
        var mc=Minecraft.getInstance();
        if(!enabled()||player!=mc.player||mc.level==null||mc.gui.screen()!=null||player.isShiftKeyDown())return;
        ItemStack item=player.getItemInHand(hand);
        if(!cannon(item)||player.getCooldowns().isOnCooldown(item))return;
        long now=System.nanoTime()/1_000_000L;
        if(pending!=null&&now-pendingAt<150)return;
        Vec3 aim=aim(mc);
        if(aim==null)return;
        world=mc.level;pending=aim;pendingItem=item.copy();pendingAt=now;
    }
    private static Vec3 aim(Minecraft mc) {
        Vec3 eye=mc.player.getEyePosition();
        // Server drill range from the local Bloodstone preset. No target is invented when pointing at sky.
        var hit=mc.level.clip(new ClipContext(eye,eye.add(mc.player.getLookAngle().scale(512)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        return hit.getType()==HitResult.Type.MISS?null:hit.getLocation().add(0,.055,0);
    }
    public static void tick(Minecraft mc) {
        if(!enabled()||mc.player==null||mc.level==null){reset();return;}
        if(world!=mc.level){reset();world=mc.level;}
        long now=System.nanoTime()/1_000_000L;var settings=BloodHelperClient.config().legendaryVisuals;
        if(pending!=null) {
            if(now-pendingAt>1500){pending=null;pendingItem=ItemStack.EMPTY;}
            else if(mc.player.getCooldowns().isOnCooldown(pendingItem)) {
                strikes.add(new Strike(pending,now,settings.orbitalRadius));
                while(strikes.size()>4)strikes.removeFirst();
                pending=null;pendingItem=ItemStack.EMPTY;
            }
        }
        strikes.removeIf(s->now-s.started>(settings.orbitalSeconds+.45)*1000);
        preview=null;
        ItemStack item=cannon(mc.player.getMainHandItem())?mc.player.getMainHandItem():mc.player.getOffhandItem();
        if(settings.orbitalPreview&&mc.gui.screen()==null&&!mc.player.isShiftKeyDown()&&cannon(item)&&!mc.player.getCooldowns().isOnCooldown(item))preview=aim(mc);
    }
    public static void extract() {
        if(!enabled())return;
        var s=BloodHelperClient.config().legendaryVisuals;long now=System.nanoTime()/1_000_000L;
        // Camera interpolation is used for drawing; the target itself follows the player's current aim.
        var mc=Minecraft.getInstance();
        if(preview!=null&&mc.player!=null&&!mc.player.isShiftKeyDown()) {
            Vec3 aim=aim(mc);if(aim!=null)draw(aim,s.orbitalRadius,UiDraw.alpha(s.orbitalColor,165),true);
        }
        for(var strike:strikes) {
            double age=(now-strike.started)/1000.0;
            double alpha=Math.min(Math.clamp(age/.12,0,1),Math.clamp((s.orbitalSeconds+.45-age)/.45,0,1));
            draw(strike.center,strike.radius,UiDraw.alpha(s.orbitalColor,(int)(230*alpha)),false);
        }
    }
    private static void draw(Vec3 center,double radius,int color,boolean aiming) {
        WorldOverlay.ring(center,radius,color);
        WorldOverlay.ring(center,.3,UiDraw.alpha(color,(int)((color>>>24)*.7)));
        WorldOverlay.line(center,center.add(0,aiming?2.2:5,0),color,1.7f);
        if(BloodHelperClient.config().legendaryVisuals.names)
            WorldOverlay.label(center.add(0,2.4,0),(aiming?"Стабшот · ≈":"Стабшот · удар · ≈")+Math.round(radius)+" м",color);
    }
    public static Vec3 preview(){return preview;}
    public static List<Strike> strikes(){return List.copyOf(strikes);}
}
