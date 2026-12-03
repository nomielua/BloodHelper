package ru.bloodhelper.client.access;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.gui.CustomFont;
import ru.bloodhelper.client.modules.ModuleDetailScreen;

import static ru.bloodhelper.client.hud.HudStyle.tr;

public final class ControlStatusScreen extends ModuleDetailScreen {
    public ControlStatusScreen() {
        super(null, tr("Статус BloodHelper", "BloodHelper status"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void renderPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        frame(graphics, tr("Статус BloodHelper", "BloodHelper status"), mouseX, mouseY);
        CustomFont.medium().draw(graphics, tr("Автономный режим", "Offline mode"), left + 18, bodyTop + 8, 16, TEXT);
    }
}
