package ru.bloodhelper.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class MenuAvatar {
    public void render(GuiGraphicsExtractor graphics, Minecraft client, int x, int y, int size) {
        UiDraw.rounded(graphics, x, y, size, size, 5, ThemeColors.surface(0xFF282B33));
        UiIcons.draw(graphics, "profiles", x + 5, y + 5, size - 10, 0xFF989BA2);
    }
}
