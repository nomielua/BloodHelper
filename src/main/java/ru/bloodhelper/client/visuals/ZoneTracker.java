package ru.bloodhelper.client.visuals;

// Adapted from Evolution ClickGUI 1.0.0 (Minions_), under permission reported by
// the project owner on 2026-10-16. See docs/licenses/README_Evolution.md.
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.LegendaryVisualSettings;

import ru.bloodhelper.client.mixin.CooldownInstanceAccessor;
import ru.bloodhelper.client.mixin.ItemCooldownsAccessor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class ZoneTracker {
   public static final List<ZoneTracker.Zone> ZONES = new ArrayList<>();
   public static final long FADE_MS = 700L;
   private static final String STAFF = "посох жителя";
   private static final String SCULK_BOW = "скалковый арбалет";
   private static final long OTHERS_MAX_MS = 60000L;
   private static final Set<BlockPos> FRESH_SCULK = new java.util.LinkedHashSet<>();
   private static long freshAt;
   private static float staffCdBefore;
   private static float bowCdBefore;
   private static long bowUsedAt;

   public static void reset() {
      ZONES.clear(); FRESH_SCULK.clear(); staffCdBefore = bowCdBefore = 0; bowUsedAt = freshAt = 0; initialized = false;
   }
   private static boolean initialized;
   public static void onBlock(BlockPos pos, BlockState state) {
      var mc = Minecraft.getInstance();
      if (!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() || !settings().trails || !settings().sculk || mc.player == null
            || pos.distToCenterSqr(mc.player.position()) > settings().distance * settings().distance) return;
      boolean sculk = state.is(Blocks.SCULK) || state.is(Blocks.SCULK_VEIN);
      if (sculk) {
         if (FRESH_SCULK.size() < 400) {
            FRESH_SCULK.add(pos.immutable());
         }

         freshAt = System.nanoTime() / 1_000_000L;
      } else {
         FRESH_SCULK.remove(pos);
         for (ZoneTracker.Zone z : ZONES) {
            z.blocks.remove(pos);
         }
      }
   }

   public static void tick(Minecraft mc) {
      if (!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() || !settings().trails || mc.level == null || mc.player == null) { reset(); return; }
      long now = System.nanoTime() / 1_000_000L;
      ZONES.removeIf(zx -> zx.fadeAt != 0L && now - zx.fadeAt > 700L);
      if (mc.level != null && mc.player != null) {
         boolean on = (ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() && settings().trails);
         float staffCd = cooldownLeft(mc, "посох жителя");
         float bowCd = cooldownLeft(mc, "скалковый арбалет");
         if (!initialized) { staffCdBefore = staffCd; bowCdBefore = bowCd; initialized = true; }
         if (on && settings().staff && settings().self && staffCd > 0.0F && staffCdBefore <= 0.0F) {
            Vec3 hit = aim(mc, 120.0);
            if (hit != null) {
               add(new ZoneTracker.Zone(ZoneTracker.Kind.STAFF, true, mc.player.getName().getString(), hit, 1.6));
            }
         }

         if (bowCd > 0.0F && bowCdBefore <= 0.0F) {
            bowUsedAt = now;
            if (on && settings().sculk && settings().self) {
               Vec3 eye = mc.player.getEyePosition();
               Vec3 hit = aim(mc, 80.0);
               Vec3 end = hit != null ? hit : eye.add(mc.player.getLookAngle().scale(40.0));
               ZoneTracker.Zone z = new ZoneTracker.Zone(ZoneTracker.Kind.SCULK, true, mc.player.getName().getString(), end, 1.0);
               z.from = eye.add(0.0, -0.25, 0.0);
               add(z);
            }
         }

         staffCdBefore = staffCd;
         bowCdBefore = bowCd;
         if (!FRESH_SCULK.isEmpty() && (now - freshAt > 250L || FRESH_SCULK.size() >= 300)) {
            if (on && settings().sculk) {
               groupSculk(mc, now);
            }

            FRESH_SCULK.clear();
         }

         for (ZoneTracker.Zone z : ZONES) {
            if (z.fadeAt == 0L) {
               long age = now - z.start;
               if (z.self) {
                  if (z.secondsLeft() <= 0.0F && age > 1500L) {
                     z.fadeAt = now;
                  }
               } else if (z.hadBlocks && z.blocks.isEmpty() || age > 60000L) {
                  z.fadeAt = now;
               }

               if (!on) {
                  z.fadeAt = now;
               }
            }
         }
      } else {
         ZONES.clear();
         FRESH_SCULK.clear();
      }
   }

   private static void groupSculk(Minecraft mc, long now) {
      Set<BlockPos> remaining=new HashSet<>(FRESH_SCULK);
      while(!remaining.isEmpty()) {
         var component=new ArrayList<BlockPos>();var queue=new java.util.ArrayDeque<BlockPos>();
         BlockPos first=remaining.iterator().next();remaining.remove(first);queue.add(first);
         while(!queue.isEmpty()) {
            BlockPos p=queue.removeFirst();component.add(p);
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {
               BlockPos next=p.offset(x,y,z);if(remaining.remove(next))queue.addLast(next);
            }
         }
         addSculkGroup(mc,now,component);
      }
   }
   private static void addSculkGroup(Minecraft mc,long now,List<BlockPos> blocks) {
      if (blocks.size() >= 3) {
         double sx = 0.0;
         double sy = 0.0;
         double sz = 0.0;

         for (BlockPos p : blocks) {
            sx += p.getX() + 0.5;
            sy += p.getY() + 1;
            sz += p.getZ() + 0.5;
         }

         int n = blocks.size();
         Vec3 c = new Vec3(sx / n, sy / n, sz / n);
         double r = 0.0;

         for (BlockPos p : blocks) {
            r = Math.max(r, Math.hypot(p.getX() + 0.5 - c.x, p.getZ() + 0.5 - c.z));
         }

         r = Math.max(2.0, Math.min(10.0, r + 0.6));

         for (ZoneTracker.Zone z : ZONES) {
            if (z.kind == ZoneTracker.Kind.SCULK && z.self && z.fadeAt == 0L && !z.hadBlocks && now - z.start < 6000L && z.center.distanceTo(c)<16) {
               z.center = c;
               z.radius = r;
               for (BlockPos block : blocks) if (z.blocks.size() < 400) z.blocks.add(block);
               z.hadBlocks = true;
               return;
            }
         }

         for (ZoneTracker.Zone z : ZONES) {
            if (z.kind == ZoneTracker.Kind.SCULK && z.fadeAt == 0L && z.center.distanceTo(c) < z.radius + 4.0) {
               for (BlockPos block : blocks) if (z.blocks.size() < 400) z.blocks.add(block);
               z.hadBlocks = true;
               z.radius = Math.max(z.radius, Math.min(10.0, r + z.center.distanceTo(c) * 0.5));
               return;
            }
         }

         boolean self = now - bowUsedAt < 6000L && settings().self && ZONES.stream().anyMatch(z -> z.self && z.kind==Kind.SCULK && z.center.distanceTo(c)<16);
         String owner = self ? mc.player.getName().getString() : "";
         Vec3 from = self ? mc.player.getEyePosition().add(0.0, -0.25, 0.0) : null;
         if (!self) {
            double best = 64.0;

            for (Player p : mc.level.players()) {
               if (p != mc.player && holds(p, "скалковый арбалет")) {
                  double d = p.position().distanceTo(c);
                  if (d < best) {
                     best = d;
                     owner = p.getName().getString();
                     from = p.getEyePosition().add(0.0, -0.25, 0.0);
                  }
               }
            }

            if (!settings().others) {
               return;
            }
         }

         ZoneTracker.Zone z = new ZoneTracker.Zone(ZoneTracker.Kind.SCULK, self, owner, c, r);
         z.from = from;
         for (BlockPos block : blocks) if (z.blocks.size() < 400) z.blocks.add(block);
         z.hadBlocks = true;
         add(z);
      }
   }

   private static void add(ZoneTracker.Zone z) {
      long now = System.nanoTime() / 1_000_000L;

      for (ZoneTracker.Zone o : ZONES) {
         if (o.kind == z.kind && o.fadeAt == 0L && o.self && z.self) {
            o.fadeAt = now;
         }
      }

      ZONES.add(z);
      while (ZONES.size() > 20) ZONES.removeFirst();

      while (ZONES.stream().filter(ox -> ox.fadeAt == 0L).count() > 10L) {
         for (ZoneTracker.Zone o : ZONES) {
            if (o.fadeAt == 0L) {
               o.fadeAt = now;
               break;
            }
         }
      }
   }

   private static Vec3 aim(Minecraft mc, double range) {
      Vec3 eye = mc.player.getEyePosition();
      Vec3 end = eye.add(mc.player.getLookAngle().scale(range));
      BlockHitResult hit = mc.level.clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.NONE, mc.player));
      return hit.getType() == Type.MISS ? null : hit.getLocation();
   }

   static float cooldownLeft(Minecraft mc, String name) {
      if (mc.player == null) {
         return 0.0F;
      }

      Inventory inv = mc.player.getInventory();
      ItemCooldownsAccessor acc = (ItemCooldownsAccessor)mc.player.getCooldowns();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack s = inv.getItem(i);
         if (named(s, name)) {
            Object group = mc.player.getCooldowns().getCooldownGroup(s);

            for (Entry<?, ?> en : acc.bloodhelper$cooldowns().entrySet()) {
               if (en.getKey().equals(group)) {
                  int end = ((CooldownInstanceAccessor)en.getValue()).bloodhelper$endTime();
                  return Math.max(0.0F, (end - acc.bloodhelper$tickCount()) / 20.0F);
               }
            }

            return 0.0F;
         }
      }

      return 0.0F;
   }

   private static boolean holds(Player p, String name) {
      return named(p.getMainHandItem(), name) || named(p.getOffhandItem(), name);
   }

   private static boolean named(ItemStack stack, String name) {
      String id=ru.bloodhelper.client.modules.LegendarySizeModule.identify(stack);
      if(id!=null) {
         String expected=switch (name) {
            case "катана дракона"->"dragon_katana"; case "легкая булава"->"lite_mace";
            case "посох жителя"->"villager_staff";case "скалковый арбалет"->"sculk_crossbow";
            case "теневой клинок"->"shadow_blade";case "лук времени"->"time_bow";default->"";
         };
         return id.equals(expected);
      }

      return !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).replace('ё', 'е').contains(name);
   }

   private static LegendaryVisualSettings settings() { return BloodHelperClient.config().legendaryVisuals; }

   private ZoneTracker() {
   }

   public enum Kind {
      STAFF,
      SCULK;
   }

   public static final class Zone {
      public final ZoneTracker.Kind kind;
      public final boolean self;
      public final String owner;
      public final long start = System.nanoTime() / 1_000_000L;
      public Vec3 center;
      public Vec3 from;
      public double radius;
      public long fadeAt;
      final Set<BlockPos> blocks = new HashSet<>();
      boolean hadBlocks;

      Zone(ZoneTracker.Kind kind, boolean self, String owner, Vec3 center, double radius) {
         this.kind = kind;
         this.self = self;
         this.owner = owner;
         this.center = center;
         this.radius = radius;
      }

      public String itemName() {
         return this.kind == ZoneTracker.Kind.STAFF ? "Посох Жителя" : "Скалковый Арбалет";
      }

      public float secondsLeft() {
         return !this.self
            ? -1.0F
            : ZoneTracker.cooldownLeft(Minecraft.getInstance(), this.kind == ZoneTracker.Kind.STAFF ? "посох жителя" : "скалковый арбалет");
      }
   }
}
