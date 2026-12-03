package ru.bloodhelper.client.modules;

import net.minecraft.world.item.ItemDisplayContext;

/** Per-render-state identity, never an ItemStack or a global current-render flag. */
public interface LegendarySizeState {
    void bloodhelper$legendaryItem(String id, ItemDisplayContext context);
    float bloodhelper$legendaryScale();
}
