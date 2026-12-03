package ru.bloodhelper.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import ru.bloodhelper.client.modules.ShulkerPreview;
import ru.bloodhelper.client.modules.ShulkerPreviewLayout;

/** Vanilla owns tooltip positioning, title/lore and deferred rendering; this owns only the grid. */
public final class ShulkerPreviewTooltip implements ClientTooltipComponent {
    private final ShulkerPreview.Payload payload;

    public ShulkerPreviewTooltip(ShulkerPreview.Payload payload) { this.payload = payload; }
    @Override public int getWidth(Font font) { return payload.layout().width(); }
    @Override public int getHeight(Font font) { return payload.layout().height() + 2; }

    @Override public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(payload.layout().scale());
        try {
            UiDraw.border(graphics, 0, 0, ShulkerPreviewLayout.WIDTH, ShulkerPreviewLayout.HEIGHT, 4,
                    ThemeColors.surface(0xFF262932), ThemeColors.line());
            int slotColor = ThemeColors.surface(0xFF101217);
            for (int slot = 0; slot < ShulkerPreviewLayout.SLOTS; slot++) {
                int sx = ShulkerPreviewLayout.slotX(slot), sy = ShulkerPreviewLayout.slotY(slot);
                UiDraw.rounded(graphics, sx, sy, 17, 17, 2, slotColor);
                var item = payload.slots().get(slot);
                if (item.isEmpty()) continue;
                graphics.fakeItem(item, sx, sy, slot);
                graphics.itemDecorations(font, item, sx, sy);
            }
        } finally { graphics.pose().popMatrix(); }
    }
}
