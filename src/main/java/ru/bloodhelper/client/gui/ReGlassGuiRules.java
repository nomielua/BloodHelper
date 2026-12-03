package ru.bloodhelper.client.gui;
/** Only background surfaces: item icons, progress indicators and text remain vanilla. */
public final class ReGlassGuiRules {
    private ReGlassGuiRules() {}
    public static boolean hasGuiGlyph(String text) {
        return text != null && text.codePoints().anyMatch(cp -> (cp >= 0xE000 && cp <= 0xF8FF)
                || (cp >= 0xF0000 && cp <= 0xFFFFD) || (cp >= 0x100000 && cp <= 0x10FFFD));
    }
    public static boolean sprite(String p) {
        return p.equals("widget/button") || p.startsWith("widget/button_")
            || p.startsWith("widget/tab") || p.startsWith("widget/scroller") || p.startsWith("widget/checkbox")
            || p.startsWith("widget/locked_button") || p.startsWith("widget/unlocked_button")
            || p.startsWith("widget/cross_button") || p.startsWith("widget/page_forward") || p.startsWith("widget/page_backward")
            || p.startsWith("widget/slider") || p.startsWith("widget/text_field")
            || p.equals("hud/hotbar") || p.startsWith("hud/hotbar_offhand")
            || p.equals("tooltip/background") || p.startsWith("container/inventory/effect_background")
            || p.startsWith("container/creative_inventory/tab_")
            || p.equals("recipe_book/tab") || p.equals("recipe_book/tab_selected") || p.startsWith("recipe_book/slot_")
            || p.startsWith("container/beacon/button") || p.startsWith("container/anvil/text_field")
            || p.startsWith("container/enchanting_table/enchantment_slot")
            || p.startsWith("container/stonecutter/recipe") || p.startsWith("container/loom/pattern");
    }
    public static boolean outline(String p) { return p.equals("hud/hotbar_selection") || p.equals("tooltip/frame") || p.equals("widget/slot_frame"); }
    public static boolean container(String p,int w,int h) {
        return w>=100 && h>=54 && (p.startsWith("textures/gui/container/") || p.equals("textures/gui/recipe_book.png"));
    }
    public static boolean background(int w,int h,int color) {
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255,a=color>>>24;
        return w>=30 && h>=8 && a>=24 && a<=224 && Math.max(r,Math.max(g,b))<=32
            && Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<=5;
    }
}
