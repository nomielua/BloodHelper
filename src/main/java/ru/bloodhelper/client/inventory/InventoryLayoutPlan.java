package ru.bloodhelper.client.inventory;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import java.util.function.BiPredicate;

/** A permutation of existing stacks. Equipment is placed first, then the ordinary inventory. */
public final class InventoryLayoutPlan {
    public record Swap(int slot, int hotbar) {}
    public record Plan(List<Swap> swaps, int missing, boolean needsBuffer) {}
    private InventoryLayoutPlan() {}
    public static Plan create(ItemStack[] current, ItemStack[] template, boolean[] locked) {
        return create(current, template, locked, (index, item) -> true);
    }
    public static Plan create(ItemStack[] current, ItemStack[] template, boolean[] locked,
                              BiPredicate<Integer, ItemStack> canPlace) {
        if ((current.length != 36 && current.length != 41) || locked.length != current.length
                || (template.length != 36 && template.length != 41) || template.length > current.length)
            throw new IllegalArgumentException("Expected 36 legacy or 41 equipment slots");
        ItemStack[] working = Arrays.stream(current).map(ItemStack::copy).toArray(ItemStack[]::new);
        List<Swap> result = new ArrayList<>();
        int missing = 0, buffer = -1;
        for (int i = 0; i < 9; i++) if (!locked[i]) buffer = i;
        if (template.length == 41) for (int dst = 36; dst < 41; dst++) {
            if (locked[dst] || equivalent(working[dst], template[dst])) continue;
            int src = -1;
            for (int i = 0; i < 41; i++) {
                // Armor already processed stays equipped. Offhand may supply armor before it is arranged.
                if (i == dst || i >= 36 && i != 40 || locked[i]) continue;
                if (template[dst].isEmpty() && i >= 36) continue;
                if (equivalent(working[i], template[dst])) { src = i; break; }
            }
            if (src < 0 || !canPlace.test(dst, working[src])) { missing++; continue; }
            List<Swap> transaction;
            if (src < 9) transaction = List.of(new Swap(dst, src));
            else {
                if (buffer < 0) return new Plan(List.of(), missing, true);
                // Bring the equipment INTO the buffer first. Swapping arbitrary buffer contents
                // into an armor slot would be rejected or split by vanilla.
                transaction = List.of(new Swap(src, buffer), new Swap(dst, buffer), new Swap(src, buffer));
            }
            ItemStack[] trial = working.clone();
            boolean legal = true;
            for (Swap swap : transaction) {
                ItemStack a = trial[swap.slot], b = trial[swap.hotbar];
                if (!canPlace.test(swap.slot, b) || !canPlace.test(swap.hotbar, a)) { legal = false; break; }
                trial[swap.slot] = b; trial[swap.hotbar] = a;
            }
            if (!legal) { missing++; continue; }
            result.addAll(transaction); working = trial;
        }
        Plan inventory = ordinary(Arrays.copyOf(working, 36), Arrays.copyOf(template, 36), Arrays.copyOf(locked, 36));
        if (inventory.needsBuffer) return new Plan(List.of(), missing + inventory.missing, true);
        result.addAll(inventory.swaps);
        return new Plan(List.copyOf(result), missing + inventory.missing, false);
    }
    private static boolean equivalent(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        a = a.copy(); b = b.copy(); a.remove(DataComponents.DAMAGE); b.remove(DataComponents.DAMAGE);
        return same(a, b);
    }
    private static Plan ordinary(ItemStack[] current, ItemStack[] template, boolean[] locked) {
        int[] desired = new int[36]; Arrays.fill(desired, -1);
        boolean[] used = new boolean[36];
        int missing = 0, buffer = -1;
        ItemStack[] have = normalized(current), want = normalized(template);
        for (int i = 0; i < 36; i++) {
            if (i < 9 && !locked[i]) buffer = i;
            if (locked[i]) { desired[i] = i; used[i] = true; }
        }
        // Claim already-correct stacks first, so identical items do not displace each other.
        for (int i = 0; i < 36; i++) if (!locked[i] && !want[i].isEmpty() && same(have[i], want[i])) {
            desired[i] = i; used[i] = true;
        }
        for (int dst = 0; dst < 36; dst++) if (!locked[dst] && desired[dst] < 0 && !want[dst].isEmpty()) {
            for (int src = 0; src < 36; src++) if (!used[src] && same(have[src], want[dst])) {
                desired[dst] = src; used[src] = true; break;
            }
            if (desired[dst] < 0) missing++;
        }
        for (int dst = 0; dst < 36; dst++) if (desired[dst] < 0 && want[dst].isEmpty()) {
            int empty = !used[dst] && have[dst].isEmpty() ? dst : -1;
            if (empty < 0) for (int src = 0; src < 36; src++) if (!used[src] && have[src].isEmpty()) { empty = src; break; }
            if (empty >= 0) { desired[dst] = empty; used[empty] = true; }
        }
        // Extras and missing requested items stay in the remaining space; nothing is discarded.
        for (int i = 0; i < 36; i++) if (desired[i] < 0 && !used[i]) { desired[i] = i; used[i] = true; }
        for (int dst = 0; dst < 36; dst++) if (desired[dst] < 0)
            for (int src = 0; src < 36; src++) if (!used[src]) { desired[dst] = src; used[src] = true; break; }
        List<Swap> swaps = new ArrayList<>(); int[] at = new int[36];
        for (int i = 0; i < 36; i++) at[i] = i;
        for (int dst = 0; dst < 36; dst++) {
            if (at[dst] == desired[dst]) continue;
            int src = 0; while (at[src] != desired[dst]) src++;
            if (dst < 9) swaps.add(new Swap(src, dst));
            else if (src < 9) swaps.add(new Swap(dst, src));
            else {
                if (buffer < 0) return new Plan(List.of(), missing, true);
                swaps.add(new Swap(dst, buffer)); swaps.add(new Swap(src, buffer)); swaps.add(new Swap(dst, buffer));
            }
            int item = at[dst]; at[dst] = at[src]; at[src] = item;
        }
        return new Plan(List.copyOf(swaps), missing, false);
    }
    private static ItemStack[] normalized(ItemStack[] items) {
        ItemStack[] result = new ItemStack[36];
        for (int i = 0; i < 36; i++) {
            result[i] = items[i].copy();
            if (!result[i].isEmpty()) result[i].remove(DataComponents.DAMAGE);
        }
        return result;
    }
    private static boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
}
