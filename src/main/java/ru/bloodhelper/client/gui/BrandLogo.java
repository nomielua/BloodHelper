package ru.bloodhelper.client.gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
public final class BrandLogo {
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath("bloodhelper", "textures/logo.png");
    private BrandLogo() {}
    public static void draw(GuiGraphicsExtractor g, int x, int y, int w) {
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0, 0, w, Math.round(w * 722f / 1105), 1105, 722, 1105, 722);
    }
}
