package ru.bloodhelper.client.modules;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import ru.bloodhelper.client.BloodHelperClient;

/** Builds only the currently hovered shulker's server-provided contents. */
public final class ShulkerPreview {
    private static ItemContainerContents cachedContents;
    private static Payload cachedPayload;
    private static Optional<TooltipComponent> cachedTooltip = Optional.empty();

    private ShulkerPreview() { }

    public record Payload(List<ItemStack> slots, ShulkerPreviewLayout layout) implements TooltipComponent { }

    public static Optional<TooltipComponent> forTooltip(ItemStack stack, Optional<TooltipComponent> original,
                                                       int screenWidth, int screenHeight) {
        var settings = BloodHelperClient.config().shulkerPreview;
        if (!settings.enabled || !original.isEmpty() || stack.isEmpty()
                || !(stack.getItem() instanceof BlockItem item)
                || !(item.getBlock() instanceof ShulkerBoxBlock)) return original;

        var contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        var layout = ShulkerPreviewLayout.fit(settings.scale, screenWidth, screenHeight);
        if (contents == cachedContents && cachedPayload != null && cachedPayload.layout().equals(layout)) return cachedTooltip;

        List<ItemStack> slots;
        if (contents == cachedContents && cachedPayload != null) slots = cachedPayload.slots();
        else {
            // copyInto preserves the original slot indices and bounds malformed oversized data to 27 slots.
            var copied = NonNullList.withSize(ShulkerPreviewLayout.SLOTS, ItemStack.EMPTY);
            contents.copyInto(copied);
            slots = List.copyOf(copied);
        }
        cachedContents = contents;
        cachedPayload = new Payload(slots, layout);
        cachedTooltip = Optional.of(cachedPayload);
        return cachedTooltip;
    }
}
