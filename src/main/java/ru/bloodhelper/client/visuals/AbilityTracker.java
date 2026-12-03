package ru.bloodhelper.client.visuals;

// Adapted from Evolution ClickGUI 1.0.0 (Minions_), under permission reported by
// the project owner on 2026-10-16. See docs/licenses/README_Evolution.md.
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.LegendaryVisualSettings;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public final class AbilityTracker {
   public static final List<AbilityTracker.Mark> MARKS = new ArrayList<>();
   private static final String BLADE = "теневой клинок";
   private static final String BOW = "лук времени";
   private static final long HOLD_GRACE_MS = 1500L;
   private static final Map<UUID, AbilityTracker.Seen> LAST = new HashMap<>();
   private static final Set<Integer> BOW_ARROWS = new HashSet<>();

   public static void reset() { LAST.clear(); BOW_ARROWS.clear(); MARKS.clear(); }
   private static boolean wanted(Player p) { return p == Minecraft.getInstance().player ? settings().self : settings().others; }
   public static void tick(Minecraft mc) {
      if (!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() || !settings().trails || mc.level == null || mc.player == null) { reset(); return; }
      long now = System.nanoTime() / 1_000_000L;
      MARKS.removeIf(m -> now > m.start() + m.durationMs());
      if (mc.level == null) {
         LAST.clear();
         BOW_ARROWS.clear();
         MARKS.clear();
      } else {
         boolean active = (ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() && settings().trails) && settings().shadow;
         Map<UUID, AbilityTracker.Seen> current = new HashMap<>();

         int observed = 0;
         for (Player p : mc.level.players()) {
            if (++observed > 64) break;
            if (!wanted(p) || p.distanceToSqr(mc.player) > settings().distance * settings().distance) continue;
            AbilityTracker.Seen before = LAST.get(p.getUUID());
            long heldAt = holds(p, "теневой клинок") ? now : (before != null ? before.bladeHeldAt() : 0L);
            boolean invisible = p.isInvisible();
            if (active && before != null && !before.invisible() && invisible && now - heldAt < 1500L) {
               add(AbilityTracker.Kind.BLADE, before, (long)(settings().shadowSeconds * 1000.0));
            }

            current.put(p.getUUID(), seen(p, invisible, heldAt));
         }

         if (active && mc.player != null) {
            for (Entry<UUID, AbilityTracker.Seen> e : LAST.entrySet()) {
               AbilityTracker.Seen s = e.getValue();
               if (!current.containsKey(e.getKey())
                  && !s.invisible()
                  && now - s.bladeHeldAt() < 1500L
                  && s.box().getCenter().distanceTo(mc.player.position()) < 48.0) {
                  add(AbilityTracker.Kind.BLADE, s, (long)(settings().shadowSeconds * 1000.0));
               }
            }
         }

         LAST.clear();
         LAST.putAll(current);
      }
   }

   public static void onEntityLoad(Entity entity) {
      if (!ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() || !settings().trails || !settings().timeBow || BOW_ARROWS.size() >= 256) return;
      if (entity instanceof AbstractArrow arrow && arrow.getOwner() instanceof Player owner && holds(owner, "лук времени")) {
         BOW_ARROWS.add(arrow.getId());
      }
   }

   public static void onEntityUnload(Entity entity) {
      BOW_ARROWS.remove(entity.getId());
   }

   public static void onDamage(Entity victim, DamageSource source) {
      if ((ru.bloodhelper.client.BloodHelperClient.config().legendaryVisualsEnabled() && settings().trails) && settings().timeBow && victim instanceof Player player && wanted(player)) {
         Entity direct = source.getDirectEntity();
         if (direct instanceof AbstractArrow) {
            boolean fromBow = BOW_ARROWS.contains(direct.getId()) || source.getEntity() instanceof Player shooter && holds(shooter, "лук времени");
            if (fromBow) {
               String name = player.getName().getString();
               MARKS.removeIf(m -> m.kind() == AbilityTracker.Kind.BOW && m.name().equals(name));
               add(AbilityTracker.Kind.BOW, seen(player, false, 0L), (long)(settings().timeBowSeconds * 1000.0));
            }
         }
      }
   }

   private static AbilityTracker.Seen seen(Player p, boolean invisible, long bladeHeldAt) {
      return new AbilityTracker.Seen(p.getName().getString(), p.getBoundingBox(), p.getYHeadRot(), p.getXRot(), p.getEyeHeight(), invisible, bladeHeldAt);
   }

   private static void add(AbilityTracker.Kind kind, AbilityTracker.Seen s, long durationMs) {
      add(kind, s.name(), s.box(), s.yaw(), s.pitch(), s.eye(), durationMs);
   }

   public static void add(AbilityTracker.Kind kind, String name, AABB box, float yaw, float pitch, float eye, long durationMs) {
      while (MARKS.size() >= 24) MARKS.removeFirst();
      MARKS.add(new AbilityTracker.Mark(kind, name, box, yaw, pitch, eye, System.nanoTime() / 1_000_000L, durationMs));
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

      return !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(itemName);
   }

   private static LegendaryVisualSettings settings() { return BloodHelperClient.config().legendaryVisuals; }

   private AbilityTracker() {
   }

   public enum Kind {
      BLADE,
      BOW;
   }

   public record Mark(AbilityTracker.Kind kind, String name, AABB box, float yaw, float pitch, float eye, long start, long durationMs) {
      public float remaining(long now) {
         return Math.max(0.0F, (float)(this.start + this.durationMs - now) / 1000.0F);
      }
   }

   private record Seen(String name, AABB box, float yaw, float pitch, float eye, boolean invisible, long bladeHeldAt) {
   }
}
