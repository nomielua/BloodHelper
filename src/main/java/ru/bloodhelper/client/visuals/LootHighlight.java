package ru.bloodhelper.client.visuals;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.UiDraw;
import ru.bloodhelper.client.modules.LegendaryItemCatalog;
import ru.bloodhelper.client.modules.LegendarySizeModule;

/** Selection and presentation adapted from Evolution's LootHighlight (Minions_), by permission.
 * Uses verified Bloodstone item identifiers first; never scans inventories or unopened containers. */
public final class LootHighlight {
    public enum Kind { LEGENDARY, TOTEM, APPLE }
    private record Found(ItemEntity entity,Kind kind,double distance) {}
    private static List<Found> items=List.of();
    private static Map<Integer,Integer> glow=Map.of();
    private static int ticks;
    private static Object world;
    private static final Set<String> EXTRA=Set.of("корона","пламенный арбалет","балиста","баллиста","незеритовое копье","кирка пве","кровавый меч","кровавый гарпун","кровавая булава");
    private LootHighlight() {}
    public static void reset() {items=List.of();glow=Map.of();ticks=0;world=null;}
    public static Kind kindOf(ItemStack stack) {
        if(stack==null||stack.isEmpty())return null;
        if(LegendarySizeModule.identify(stack)!=null)return Kind.LEGENDARY;
        // Older server items have only a literal name; exact family names avoid loose substring matches.
        String raw=ChatFormatting.stripFormatting(stack.getHoverName().getString());
        String name=(raw==null?"":raw).toLowerCase(Locale.ROOT).replace('ё','е').strip();
        if(EXTRA.contains(name) || LegendaryItemCatalog.weapons().stream().anyMatch(w->name.equals(w.ru().toLowerCase(Locale.ROOT).replace('ё','е')) || name.equals(w.en().toLowerCase(Locale.ROOT))))return Kind.LEGENDARY;
        if(stack.is(Items.TOTEM_OF_UNDYING))return Kind.TOTEM;
        return stack.is(Items.ENCHANTED_GOLDEN_APPLE)?Kind.APPLE:null;
    }
    private static boolean enabled(Kind k) {
        var s=BloodHelperClient.config().legendaryVisuals;
        return switch(k){case LEGENDARY->s.legendary;case TOTEM->s.totems;case APPLE->s.enchantedApples;};
    }
    private static int color(Kind k) {
        var s=BloodHelperClient.config().legendaryVisuals;
        return switch(k){case LEGENDARY->s.legendaryColor;case TOTEM->s.totemColor;case APPLE->s.appleColor;};
    }
    public static void tick(Minecraft mc) {
        var s=BloodHelperClient.config().legendaryVisuals;
        if(!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled()||!s.loot||mc.player==null||mc.level==null) {reset();return;}
        if(world!=mc.level) {reset();world=mc.level;}
        if(ticks++%4!=0)return;
        var found=new ArrayList<Found>();
        // Spatial query is once per four ticks, with at most 32 nearest markers retained.
        for(var item:mc.level.getEntitiesOfClass(ItemEntity.class,mc.player.getBoundingBox().inflate(s.distance))) {
            double distance=item.distanceToSqr(mc.player);if(distance>s.distance*s.distance || item.isRemoved())continue;
            Kind kind=kindOf(item.getItem());if(kind!=null&&enabled(kind))found.add(new Found(item,kind,distance));
        }
        found.sort(Comparator.comparingDouble(Found::distance));items=List.copyOf(found.subList(0,Math.min(32,found.size())));
    }
    public static void extract(float partial) {
        glow=Map.of();var s=BloodHelperClient.config().legendaryVisuals;
        var mc=Minecraft.getInstance();
        if(!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled()||!s.loot||mc.level!=world||mc.gui.screen()!=null||mc.gui.hud.isHidden())return;
        Map<Integer,Integer> next=new HashMap<>();
        for(var f:items) {
            if(f.entity.isRemoved()||!enabled(f.kind)||f.entity.distanceToSqr(mc.player)>s.distance*s.distance)continue;
            var pos=f.entity.getPosition(partial).add(0,.2,0);
            int color=color(f.kind);
            if("OUTLINE".equals(s.lootStyle))next.put(f.entity.getId(),color);
            else {
                double phase=.5+.5*Math.sin(System.nanoTime()/1_000_000_000.0*2.1+f.entity.getId());
                WorldOverlay.ring(pos.add(0,-.15,0),.4+.04*phase,UiDraw.alpha(color,(int)(165+35*phase)));
                if(s.beams)WorldOverlay.line(pos,pos.add(0,1.4,0),UiDraw.alpha(color,170),1);
            }
            if(s.names) {
                var stack=f.entity.getItem();String name=stack.getHoverName().getString();
                if(stack.getCount()>1)name+=" ×"+stack.getCount();
                WorldOverlay.label(pos.add(0,s.beams&& !"OUTLINE".equals(s.lootStyle)?1.5:.4,0),name,color);
            }
        }
        glow=Map.copyOf(next);
    }
    public static int selectedCount() {return items.size();}
    public static int glowColor(Entity e) {
        var mc=Minecraft.getInstance();var s=BloodHelperClient.config().legendaryVisuals;
        return ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled()&&s.loot&&"OUTLINE".equals(s.lootStyle)&&mc.gui.screen()==null&&!mc.gui.hud.isHidden()&&e.level()==world
                &&e instanceof ItemEntity item&&!e.isRemoved()&&mc.player!=null&&item.distanceToSqr(mc.player)<=s.distance*s.distance
                &&kindOf(item.getItem())!=null&&enabled(kindOf(item.getItem()))&&WorldProjection.visible(item.position().add(0,.2,0))?glow.getOrDefault(e.getId(),0):0;
    }
}
