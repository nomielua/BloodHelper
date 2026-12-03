package ru.bloodhelper.client.hud;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.gui.UiIcons;

/** The local player's armor, either one labelled panel or four independent HUD pieces. */
public final class ArmorWidget {
    private static final int WARNING = 0xFFFF6570;
    private static final int HEADER_HEIGHT = 21;
    private ArmorWidget() {}

    public static void render(GuiGraphicsExtractor g, ClientConfig c, boolean preview) {
        var settings = c.armor;
        var armor = preview ? previewArmor() : InventorySnapshot.capture().armor();
        long equipped = armor.stream().filter(piece -> !piece.item().isEmpty()).count();
        if (!preview && (armor.isEmpty() || (settings.hideWhenEmpty && equipped == 0))) return;
        if ("SEPARATE".equals(settings.layout)) {
            renderSeparate(g, c, armor);
            return;
        }

        boolean vertical = "VERTICAL".equals(settings.orientation);
        int cellWidth = settings.showNames ? 98 : 40;
        int rowHeight = vertical ? 26 : settings.showNames ? 61 : 45;
        int width = vertical ? (settings.showNames ? 188 : 104) : cellWidth * armor.size();
        int headerHeight = c.hudTitle("armor") ? HEADER_HEIGHT : 0;
        int height = headerHeight + rowHeight * (vertical ? armor.size() : 1);
        HudRenderer.begin(g, "armor", settings.position, settings.alignment, settings.bottom, width, height);
        try {
            if (settings.background) HudStyle.panel(g, width, height, c);
            if (c.hudTitle("armor")) {
                HudStyle.divider(g, 6, 19, width - 12);
                UiIcons.draw(g, "armor", 5, 4, 12, HudStyle.MUTED);
                HudStyle.strong(g, HudStyle.tr(c, "Броня", "Armor"), 25, 3, HudStyle.TEXT, settings.shadow);
                String count = equipped + "/4";
                HudStyle.label(g, count, width - 7 - HudStyle.labelWidth(count), 4, HudStyle.FAINT, settings.shadow);
            }
            for (int i = 0; i < armor.size(); i++) {
                var piece = armor.get(i);
                if (vertical) {
                    int y = headerHeight + i * rowHeight;
                    if (c.hudTitle("armor") && i > 0) HudStyle.divider(g, 7, y - 1, width - 14);
                    renderRow(g, c, piece, y, width);
                } else {
                    int x = i * cellWidth;
                    if (c.hudTitle("armor") && i > 0) HudStyle.separator(g, x, headerHeight + 3, rowHeight - 8);
                    renderCell(g, c, piece, x, headerHeight, cellWidth);
                }
            }
        } finally { g.pose().popMatrix(); }
    }

    private static void renderSeparate(GuiGraphicsExtractor g, ClientConfig c, List<InventorySnapshot.ArmorPiece> armor) {
        var settings = c.armor;
        int width = settings.showNames ? 188 : 40;
        int height = settings.showNames ? 28 : 45;
        for (var piece : armor) {
            String slot = slotKey(piece.slot());
            HudRenderer.begin(g, "armor." + slot, settings.partPosition(slot), "LEFT", false, width, height);
            try {
                if (settings.background) HudStyle.panel(g, width, height, c);
                if (settings.showNames) renderRow(g, c, piece, 2, width);
                else renderCell(g, c, piece, 0, 0, width);
            } finally { g.pose().popMatrix(); }
        }
    }

    private static void renderCell(GuiGraphicsExtractor g, ClientConfig c, InventorySnapshot.ArmorPiece piece, int x, int y, int width) {
        var settings = c.armor;
        if (!piece.item().isEmpty()) g.item(piece.item(), x + (width - 16) / 2, y + 3);
        else UiIcons.draw(g, "shield", x + (width - 12) / 2, y + 5, 12, HudStyle.FAINT);
        if (settings.showNames) {
            String name = HudStyle.fit(piece.item().isEmpty() ? emptySlot(piece.slot()) : piece.displayName(), width - 12);
            HudStyle.text(g, name, x + (width - HudStyle.width(name)) / 2, y + 23, HudStyle.MUTED, settings.shadow);
        }
        var durability = piece.durability();
        int color = durability.low(settings.warnPercent) ? WARNING : HudStyle.MUTED;
        String value = HudStyle.fitStrong(durability.display(settings.durabilityMode), width - 6);
        int valueY = settings.showNames ? 38 : 23;
        HudStyle.strong(g, value, x + (width - HudStyle.strongWidth(value)) / 2, y + valueY, color, settings.shadow);
        if (durability.damageable()) HudStyle.progress(g, "armor." + piece.slot(), x + 5, y + valueY + 17, width - 10, durability.fraction(), color == WARNING ? color : HudStyle.BAR);
    }

    private static void renderRow(GuiGraphicsExtractor g, ClientConfig c, InventorySnapshot.ArmorPiece piece, int y, int width) {
        var settings = c.armor;
        if (!piece.item().isEmpty()) g.item(piece.item(), 5, y + 2);
        else UiIcons.draw(g, "shield", 7, y + 4, 12, HudStyle.FAINT);
        var durability = piece.durability();
        String value = HudStyle.fitStrong(durability.display(settings.durabilityMode), width - 36);
        int valueX = width - 7 - HudStyle.strongWidth(value);
        if (settings.showNames) {
            String name = piece.item().isEmpty() ? emptySlot(piece.slot()) : piece.displayName();
            HudStyle.text(g, HudStyle.fit(name, valueX - 32), 27, y + 3, HudStyle.TEXT, settings.shadow);
        }
        int color = durability.low(settings.warnPercent) ? WARNING : HudStyle.MUTED;
        HudStyle.strong(g, value, valueX, y + 3, color, settings.shadow);
        if (durability.damageable()) HudStyle.progress(g, "armor." + piece.slot(), 27, y + 18, width - 34, durability.fraction(), color == WARNING ? color : HudStyle.BAR);
    }

    private static String slotKey(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "head";
            case CHEST -> "chest";
            case LEGS -> "legs";
            default -> "feet";
        };
    }

    private static String emptySlot(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> HudStyle.tr("Нет шлема", "No helmet");
            case CHEST -> HudStyle.tr("Нет нагрудника", "No chestplate");
            case LEGS -> HudStyle.tr("Нет поножей", "No leggings");
            default -> HudStyle.tr("Нет ботинок", "No boots");
        };
    }

    private static List<InventorySnapshot.ArmorPiece> previewArmor() {
        ItemStack helmet = new ItemStack(Items.NETHERITE_HELMET);
        ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
        ItemStack legs = new ItemStack(Items.NETHERITE_LEGGINGS);
        ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
        helmet.setDamageValue(Math.round(helmet.getMaxDamage() * .16f));
        chest.setDamageValue(Math.round(chest.getMaxDamage() * .83f));
        legs.setDamageValue(Math.round(legs.getMaxDamage() * .42f));
        boots.setDamageValue(Math.round(boots.getMaxDamage() * .07f));
        return List.of(InventorySnapshot.armorPiece(EquipmentSlot.HEAD, helmet),
                InventorySnapshot.armorPiece(EquipmentSlot.CHEST, chest),
                InventorySnapshot.armorPiece(EquipmentSlot.LEGS, legs),
                InventorySnapshot.armorPiece(EquipmentSlot.FEET, boots));
    }
}
