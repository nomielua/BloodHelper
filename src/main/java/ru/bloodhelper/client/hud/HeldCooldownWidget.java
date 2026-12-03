package ru.bloodhelper.client.hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.mixin.ItemCooldownsAccessor;
import ru.bloodhelper.client.mixin.CooldownInstanceAccessor;
import ru.bloodhelper.client.gui.UiDraw;
public final class HeldCooldownWidget {
    private static HudRenderer.Bounds bounds;
    public static HudRenderer.Bounds bounds(){return bounds;}
    public static void clear(){bounds=null;}
    private HeldCooldownWidget() {}
    public static void render(GuiGraphicsExtractor g, ClientConfig c) {
        bounds=null;
        var mc = Minecraft.getInstance();
        if (!c.cooldowns.enabled || !c.cooldowns.nearCrosshair || mc.player == null
                || mc.gui.screen() != null || !mc.options.getCameraType().isFirstPerson() || mc.player.isSpectator()) return;
        var stack = mc.player.getMainHandItem();
        if (stack.isEmpty()) return;
        var manager = mc.player.getCooldowns();
        var group = manager.getCooldownGroup(stack);
        if (group.toString().equals(c.pvp.cooldownGroup)) return;
        var access = (ItemCooldownsAccessor)manager;
        Object raw = access.bloodhelper$cooldowns().get(group);
        if (!(raw instanceof CooldownInstanceAccessor cd)) return;
        int left = cd.bloodhelper$endTime() - access.bloodhelper$tickCount();
        if (left <= 0) return;
        String label = String.format(java.util.Locale.ROOT, "%.1f", left / 20.0) + HudStyle.tr("с", "s");
        int x = g.guiWidth()/2 + 13, y = g.guiHeight()/2 - 9;
        int width = 23 + HudStyle.width(label);
        bounds=new HudRenderer.Bounds(x,y,width,20);
        g.pose().pushMatrix();
        try {
            g.pose().translate(Math.min(x, Math.max(0,g.guiWidth()-width)), y);
            UiDraw.rounded(g,0,0,width,20,6,0xB0101115);
            g.item(stack,2,2);
            HudStyle.text(g,label,21,5,HudStyle.TEXT,true);
        } finally { g.pose().popMatrix(); }
    }
}
