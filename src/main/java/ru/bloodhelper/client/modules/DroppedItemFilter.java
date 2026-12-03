package ru.bloodhelper.client.modules;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import ru.bloodhelper.client.config.DroppedItemFilterSettings;

/** Constant-time render predicate; does not remove entities, alter pickups, or inspect lore. */
public final class DroppedItemFilter {
    private record RenderRules(boolean enabled, Set<net.minecraft.world.item.Item> items,
                               java.util.Map<net.minecraft.world.item.Item,Set<net.minecraft.resources.Identifier>> potions) {}
    private static volatile RenderRules rules = new RenderRules(false,Set.of(),java.util.Map.of());
    private DroppedItemFilter() {}
    public record Rules(boolean enabled, Set<String> items, Set<String> potions) {
        public boolean hides(String item, String potion) {
            return enabled && (items.contains(item) || potion != null && potions.contains(item + '\0' + potion));
        }
    }
    public static Rules compile(boolean optimizerEnabled, DroppedItemFilterSettings settings) {
        var items = new HashSet<String>(); var potions = new HashSet<String>();
        for (var entry : settings.selected) {
            if (entry.potionId.isEmpty()) items.add(entry.itemId);
            else potions.add(entry.key());
        }
        return new Rules(optimizerEnabled && settings.enabled, Set.copyOf(items), Set.copyOf(potions));
    }
    public static void configure(boolean optimizerEnabled, DroppedItemFilterSettings settings) {
        if(!optimizerEnabled||!settings.enabled||settings.selected.isEmpty()){rules=new RenderRules(false,Set.of(),java.util.Map.of());return;}
        var items=new HashSet<net.minecraft.world.item.Item>();
        var potions=new java.util.HashMap<net.minecraft.world.item.Item,Set<net.minecraft.resources.Identifier>>();
        for(var entry:settings.selected){
            var item=BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(entry.itemId));
            if(item==null||item==net.minecraft.world.item.Items.AIR)continue;
            if(entry.potionId.isEmpty())items.add(item);
            else potions.computeIfAbsent(item,ignored->new HashSet<>()).add(net.minecraft.resources.Identifier.parse(entry.potionId));
        }
        potions.replaceAll((item,variants)->Set.copyOf(variants));
        rules=new RenderRules(true,Set.copyOf(items),java.util.Map.copyOf(potions));
    }
    public static boolean hides(ItemStack stack) {
        RenderRules current = rules;
        if(!current.enabled||stack==null||stack.isEmpty())return false;
        if(current.items.contains(stack.getItem()))return true;
        var variants=current.potions.get(stack.getItem());if(variants==null)return false;
        var contents=stack.get(DataComponents.POTION_CONTENTS);
        return contents!=null&&contents.potion().flatMap(holder->holder.unwrapKey()).map(key->variants.contains(key.identifier())).orElse(false);
    }
}
