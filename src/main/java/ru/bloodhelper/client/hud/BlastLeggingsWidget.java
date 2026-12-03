package ru.bloodhelper.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.modules.CombatStateModule;

/** Reads the actual leggings equipment slot, never item names or tooltip text. */
public final class BlastLeggingsWidget {
    private BlastLeggingsWidget() {}
    public static int blastLevel(ItemStack item) {
        if (item.isEmpty()) return 0;
        for (var entry : item.getEnchantments().entrySet())
            if (entry.getKey().is(Enchantments.BLAST_PROTECTION)) return entry.getIntValue();
        return 0;
    }
    public static void render(GuiGraphicsExtractor g, ClientConfig config, boolean preview) {
        var mc = Minecraft.getInstance();
        var settings = config.combatHud.blastLeggings;
        if (!preview && (mc.gui.screen() != null || mc.player == null || !mc.player.isAlive()
                || settings.onlyInCombat && !CombatStateModule.active())) return;
        ItemStack item = preview ? new ItemStack(Items.DIAMOND_LEGGINGS) : mc.player.getItemBySlot(EquipmentSlot.LEGS);
        int level = preview ? 4 : blastLevel(item);
        if (level <= 0) return;
        if (preview) item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        HudRenderer.begin(g, "blastLeggings", settings.position, "LEFT", false, 20, settings.showLevel ? 29 : 20);
        try {
            g.item(item, 2, 2);
            if (settings.showLevel) {
                String text = Integer.toString(level);
                HudStyle.label(g, text, (20 - HudStyle.labelWidth(text)) / 2, 20, HudStyle.TEXT, true);
            }
        } finally { g.pose().popMatrix(); }
    }
}
