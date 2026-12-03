package ru.bloodhelper.client.visuals;

// Adapted from Evolution ClickGUI 1.0.0 (Minions_), under permission reported by
// the project owner on 2026-10-16. See docs/licenses/README_Evolution.md.
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.LegendaryVisualSettings;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class TrailTracker {
   public static final List<TrailTracker.Trail> TRAILS = new ArrayList<>();
   public static final long FADE_MS = 700L;
   private static final int MAX_TRAILS = 8;
   private static final long USE_WINDOW_MS = 800L;
   private static final String KATANA = "катана дракона";
   private static final String MACE = "легкая булава";
   private static final Map<UUID, TrailTracker.State> STATES = new HashMap<>();
   private static float katanaCdBefore;
   private static float maceCdBefore;
   private static long katanaUsedAt;
   private static long maceUsedAt;
   private static boolean katanaHasCooldown;
   private static boolean maceHasCooldown;

   public static void reset() {
      STATES.clear(); TRAILS.clear(); katanaCdBefore = maceCdBefore = 0;
      katanaUsedAt = maceUsedAt = 0; katanaHasCooldown = maceHasCooldown = false;
      initialized = false;
   }
   private static boolean initialized;
   public static void tick(Minecraft mc) {
      if (!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() || !settings().trails || mc.level == null || mc.player == null) { reset(); return; }
      long now = System.nanoTime() / 1_000_000L;
      TRAILS.removeIf(tx -> tx.fadeAt != 0L && now - tx.fadeAt > 700L);
      if (mc.level != null && mc.player != null) {
         boolean on = (ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() && settings().trails);
         float katanaCd = cooldownPercent(mc, "катана дракона");
         float maceCd = cooldownPercent(mc, "легкая булава");
         if (!initialized) { katanaCdBefore = katanaCd; maceCdBefore = maceCd; initialized = true; }
         if (katanaCd > 0.0F && katanaCdBefore <= 0.0F) {
            katanaUsedAt = now;
            katanaHasCooldown = true;
         }

         if (maceCd > 0.0F && maceCdBefore <= 0.0F) {
            maceUsedAt = now;
            maceHasCooldown = true;
         }

         katanaCdBefore = katanaCd;
         maceCdBefore = maceCd;
         Map<UUID, TrailTracker.State> seen = new HashMap<>();

         int observed = 0;
         for (Player p : mc.level.players()) {
            if (++observed > 64) break;
            if (p.distanceToSqr(mc.player) > settings().distance * settings().distance || p.isInvisible()) continue;
            boolean self = p == mc.player;
            TrailTracker.State s = STATES.computeIfAbsent(p.getUUID(), k -> new TrailTracker.State());
            seen.put(p.getUUID(), s);
            Vec3 pos = p.position();
            Vec3 prev = s.history.isEmpty() ? pos : s.history.get(s.history.size() - 1);
            s.history.add(pos);

            while (s.history.size() > 5) {
               s.history.remove(0);
            }

            boolean katanaNow = holds(p, "катана дракона");
            boolean maceNow = holds(p, "легкая булава");
            boolean wanted = on && (self ? settings().self : settings().others);
            if (wanted) {
               double step = pos.distanceTo(prev);
               double jump = pos.distanceTo(s.history.get(0));
               if (step > 2.5 && jump > 6.0 && jump < 26.0 && now - s.lastTeleport > 1000L) {
                  s.lastTeleport = now;
                  s.jumpFrom = s.history.get(0);
                  s.jumpTo = pos;
                  s.jumpAt = now;
                  s.history.clear();
                  s.history.add(pos);
                  if (!self && s.katanaBefore && katanaNow) {
                     startTeleport(p.getUUID(), false, s);
                  }
               }

               double dy = pos.y - prev.y;
               if (dy > 0.9 && now - s.boostAt > 1000L) {
                  s.boostAt = now;
                  s.boostFrom = prev;
                  s.boostTo = pos;
                  if (!self && s.maceBefore && maceNow) {
                     startBoost(p.getUUID(), false, s, now);
                  }
               }

               if (self) {
                  boolean katanaUse = katanaHasCooldown ? Math.abs(katanaUsedAt - s.jumpAt) < 800L : s.katanaBefore && katanaNow;
                  if (s.jumpFrom != null && now - s.jumpAt < 800L && katanaUse) {
                     startTeleport(p.getUUID(), true, s);
                  }

                  boolean maceUse = maceHasCooldown ? Math.abs(maceUsedAt - s.boostAt) < 800L : s.maceBefore && maceNow;
                  if (s.boostFrom != null && now - s.boostAt < 800L && maceUse) {
                     startBoost(p.getUUID(), true, s, now);
                  }
               }
            }

            s.katanaBefore = katanaNow;
            s.maceBefore = maceNow;

            for (TrailTracker.Trail t : TRAILS) {
               if (t.recording && t.owner.equals(p.getUUID())) {
                  Vec3 last = t.points.get(t.points.size() - 1);
                  Vec3 point = pos.add(0.0, 0.2, 0.0);
                  if (t.points.size() < 96 && point.distanceTo(last) > 0.6) {
                     t.points.add(point);
                     t.version++;
                  }

                  if (p.onGround() && now - t.recordStart > 400L || now - t.recordStart > 6000L) {
                     t.recording = false;
                  }
               }
            }
         }

         for (TrailTracker.Trail t : TRAILS) {
            if (t.recording && !seen.containsKey(t.owner)) {
               t.recording = false;
            }
         }

         STATES.keySet().retainAll(seen.keySet());
         long fallback = (long)(settings().trailSeconds * 1000.0);

         for (TrailTracker.Trail t : TRAILS) {
            if (t.fadeAt == 0L && !t.recording) {
               long age = now - t.start;
               if (t.self) {
                  float percent = t.kind == TrailTracker.Kind.KATANA ? katanaCd : maceCd;
                  boolean cd = percent > 0.0F;
                  if (cd && !t.sawCooldown) {
                     t.sawCooldown = true;
                     t.cdFirst = percent;
                     t.cdSeenAt = now;
                  }

                  t.cdNow = percent;
                  if (t.sawCooldown && !cd && age > 1500L || !t.sawCooldown && age > fallback) {
                     t.fadeAt = now;
                  }
               } else if (age > fallback) {
                  t.fadeAt = now;
               }
            }
         }

         while (TRAILS.size() > 16) TRAILS.removeFirst();
         long alive = TRAILS.stream().filter(tx -> tx.fadeAt == 0L).count();

         for (TrailTracker.Trail t : TRAILS) {
            if (alive <= 8L) {
               break;
            }

            if (t.fadeAt == 0L) {
               t.fadeAt = now;
               alive--;
            }
         }
      } else {
         STATES.clear();
         TRAILS.clear();
      }
   }

   private static void startTeleport(UUID owner, boolean self, TrailTracker.State s) {
      if (!settings().katana) {
         s.jumpFrom = null;
      } else {
         replace(owner, TrailTracker.Kind.KATANA);
         TrailTracker.Trail t = new TrailTracker.Trail(TrailTracker.Kind.KATANA, owner, self);
         t.points.add(s.jumpFrom.add(0.0, 0.9, 0.0));
         t.points.add(s.jumpTo.add(0.0, 0.9, 0.0));
         TRAILS.add(t);
         s.jumpFrom = null;
      }
   }

   private static void startBoost(UUID owner, boolean self, TrailTracker.State s, long now) {
      if (!settings().mace) {
         s.boostFrom = null;
      } else {
         replace(owner, TrailTracker.Kind.MACE);
         TrailTracker.Trail t = new TrailTracker.Trail(TrailTracker.Kind.MACE, owner, self);
         t.points.add(s.boostFrom.add(0.0, 0.2, 0.0));
         t.points.add(s.boostTo.add(0.0, 0.2, 0.0));
         t.recording = true;
         t.recordStart = now;
         TRAILS.add(t);
         s.boostFrom = null;
      }
   }

   private static void replace(UUID owner, TrailTracker.Kind kind) {
      long now = System.nanoTime() / 1_000_000L;

      for (TrailTracker.Trail t : TRAILS) {
         if (t.owner.equals(owner) && t.kind == kind && t.fadeAt == 0L) {
            t.fadeAt = now;
            t.recording = false;
         }
      }
   }

   private static float cooldownPercent(Minecraft mc, String itemName) {
      Inventory inv = mc.player.getInventory();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack s = inv.getItem(i);
         if (named(s, itemName)) {
            return mc.player.getCooldowns().getCooldownPercent(s, 0.0F);
         }
      }

      return 0.0F;
   }

   private static boolean holds(Player p, String itemName) {
      return named(p.getMainHandItem(), itemName) || named(p.getOffhandItem(), itemName);
   }

   private static boolean named(ItemStack stack, String itemName) {
      String id=ru.bloodhelper.client.modules.LegendarySizeModule.identify(stack);
      if(id!=null) {
         String expected=switch (itemName) {
            case "катана дракона"->"dragon_katana"; case "легкая булава"->"lite_mace";
            case "посох жителя"->"villager_staff";case "скалковый арбалет"->"sculk_crossbow";
            case "теневой клинок"->"shadow_blade";case "лук времени"->"time_bow";default->"";
         };
         return id.equals(expected);
      }

      return !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).replace('ё', 'е').contains(itemName);
   }

   private static LegendaryVisualSettings settings() { return BloodHelperClient.config().legendaryVisuals; }

   private TrailTracker() {
   }

   public enum Kind {
      KATANA,
      MACE;
   }

   private static final class State {
      final List<Vec3> history = new ArrayList<>();
      boolean katanaBefore;
      boolean maceBefore;
      long lastTeleport;
      long jumpAt;
      long boostAt;
      Vec3 jumpFrom;
      Vec3 jumpTo;
      Vec3 boostFrom;
      Vec3 boostTo;
   }

   public static final class Trail {
      public final TrailTracker.Kind kind;
      public final UUID owner;
      public final boolean self;
      public final long start;
      public final List<Vec3> points = new ArrayList<>();
      boolean recording;
      boolean sawCooldown;
      long recordStart;
      public long fadeAt;
      public int version;
      float cdFirst;
      float cdNow;
      long cdSeenAt;
      public final String ownerName;

      Trail(TrailTracker.Kind kind, UUID owner, boolean self) {
         this.kind = kind;
         this.owner = owner;
         this.self = self;
         this.start = System.nanoTime() / 1_000_000L;
         ClientLevel level = Minecraft.getInstance().level;
         Player p = level == null ? null : level.getPlayerByUUID(owner);
         this.ownerName = p == null ? "" : p.getName().getString();
      }

      public String itemName() {
         return this.kind == TrailTracker.Kind.KATANA ? "Катана Дракона" : "Лёгкая Булава";
      }

      public long remainingMs(long now) {
         if (this.fadeAt != 0L) {
            return 0L;
         } else if (this.recording) {
            return -1L;
         } else if (this.self && this.sawCooldown) {
            float used = this.cdFirst - this.cdNow;
            return !(used < 0.01F) && now - this.cdSeenAt >= 300L ? (long)(this.cdNow / (used / (float)(now - this.cdSeenAt))) : -1L;
         } else {
            return Math.max(0L, (long)(settings().trailSeconds * 1000.0) - (now - this.start));
         }
      }
   }
}
