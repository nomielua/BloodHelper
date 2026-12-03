package ru.bloodhelper.client.modules;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.*;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.blaze3d.platform.InputConstants;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;
import ru.bloodhelper.client.mixin.ContainerBoundsAccessor;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Searches only the open menu's received slots; never moves items or queries other containers. */
public final class InventorySearch {
    private static State active;
    private InventorySearch() {}
    private static final class State {
        final Screen screen;
        final GuiTextField field = new GuiTextField(0,0,180,18,"");
        final Map<Integer,Cached> cache = new HashMap<>();
        boolean visible;
        Object translations;
        State(Screen screen) {
            this.screen=screen; field.setMaxLength(80); field.setTextSize(10);
            // Search text is matched against cached tooltips; typing never rebuilds unchanged item lore.
        }
    }
    private record Cached(ItemStack stack, String text, String query, boolean matches) {}
    public static void attach(Screen screen) {
        if (!BloodHelperClient.config().inventorySearch || !(screen instanceof AbstractContainerScreen<?>)) return;
        State s = active != null && active.screen == screen ? active : new State(screen);
        active=s;
        ScreenEvents.afterExtract(screen).register((owner,g,x,y,delta)->render(s,g,x,y));
        ScreenEvents.remove(screen).register(owner->{if(active==s)active=null;});
        ScreenKeyboardEvents.allowKeyPress(screen).register((owner,e)->!key(s,e));
        ScreenMouseEvents.allowMouseClick(screen).register((owner,e)-> {
            if (!usable(s) || !s.visible) return true;
            boolean hit=s.field.mouseClicked(e,false);
            if(!hit)s.field.setFocused(false);
            return !hit;
        });
        ScreenMouseEvents.allowMouseDrag(screen).register((owner,e,dx,dy)-> !usable(s) || !s.visible || !s.field.mouseDragged(e,dx,dy));
        ScreenMouseEvents.allowMouseRelease(screen).register((owner,e)-> !usable(s) || !s.visible || !s.field.mouseReleased(e));
    }
    private static boolean usable(State s) {
        return s != null && BloodHelperClient.config().inventorySearch && Minecraft.getInstance().gui.screen()==s.screen;
    }
    private static boolean key(State s, KeyEvent e) {
        if(!usable(s))return false;
        if(e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_F && (e.modifiers() & com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL)!=0) {
            s.visible=true; s.field.setFocused(true); return true;
        }
        if(!s.visible)return false;
        if(e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            if(!s.field.getValue().isEmpty())s.field.setValue("");
            else { s.visible=false; s.field.setFocused(false); }
            return true;
        }
        if(s.field.isFocused()) {
            if(e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) s.field.setFocused(false);
            else s.field.keyPressed(e);
            // Inventory binds, Q and number keys must not fire while typing.
            return true;
        }
        return false;
    }
    public static boolean character(CharacterEvent event) {
        return usable(active) && active.visible && active.field.isFocused() && active.field.charTyped(event);
    }
    private static void render(State s, GuiGraphicsExtractor g, int mx, int my) {
        if(!usable(s)||!s.visible)return;
        var bounds=(ContainerBoundsAccessor)s.screen;
        int w=Math.min(220,Math.max(80,g.guiWidth()-12));
        int x=Math.clamp(bounds.bloodhelper$left(),6,Math.max(6,g.guiWidth()-w-6));
        int above=bounds.bloodhelper$top()-27;
        int below=bounds.bloodhelper$top()+bounds.bloodhelper$height()+5;
        int y=above>=6 ? above : Math.min(g.guiHeight()-24,below);
        UiDraw.border(g,x,y,w,22,5,0xEE13151B,0xFF6D7C93);
        s.field.setX(x+6);s.field.setY(y+3);s.field.setWidth(w-12);s.field.setHeight(17);
        s.field.setHint(tr("Найти предмет · Esc — очистить","Find item · Esc to clear"));
        s.field.render(g,mx,my,0);
    }
    public static void slot(GuiGraphicsExtractor g, Slot slot) {
        State s=active;
        if(!usable(s)||!s.visible||s.field.getValue().isBlank()||!slot.isActive()||!slot.hasItem())return;
        Object translations=UiLanguage.cacheToken();
        if(s.translations!=translations){s.cache.clear();s.translations=translations;}
        ItemStack stack=slot.getItem();
        Cached cached=s.cache.get(slot.index);
        if(cached==null || !ItemStack.isSameItemSameComponents(cached.stack,stack)) {
            StringBuilder text=new StringBuilder(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            var mc=Minecraft.getInstance();
            for(var line:stack.getTooltipLines(Item.TooltipContext.of(mc.level),mc.player,TooltipFlag.NORMAL))
                text.append(' ').append(line.getString());
            cached=new Cached(stack.copy(),text.toString(),s.field.getValue(),ItemSearchQuery.matches(text.toString(),s.field.getValue()));
            s.cache.put(slot.index,cached);
        }
        if(!cached.query.equals(s.field.getValue())) {
            cached=new Cached(cached.stack,cached.text,s.field.getValue(),ItemSearchQuery.matches(cached.text,s.field.getValue()));
            s.cache.put(slot.index,cached);
        }
        if(!cached.matches)g.fill(slot.x,slot.y,slot.x+16,slot.y+16,0xB0000000);
        else UiDraw.outline(g,slot.x-1,slot.y-1,18,18,2,0xFF8AE0C0);
    }
}
