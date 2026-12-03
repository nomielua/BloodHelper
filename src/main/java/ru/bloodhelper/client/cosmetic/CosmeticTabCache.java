package ru.bloodhelper.client.cosmetic;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/** Avoid rebuilding every colored letter at every render; never retains disconnected players. */
public final class CosmeticTabCache {
    private record Painted(Component original,int signature,NicknamePalette palette,long frame,Component result) {}
    private final Map<PlayerInfo,Painted> entries=new WeakHashMap<>();
    public Component color(PlayerInfo player,Component original,String nickname,NicknamePalette palette,long time) {
        long frame=palette.animated()?time/33:0;int signature=original.hashCode();Painted previous=entries.get(player);
        if(previous!=null&&previous.frame==frame&&previous.signature==signature&&previous.palette.equals(palette)&&previous.original.equals(original))return previous.result;
        Component result=CosmeticNameText.color(original,nickname,palette,time);
        if(entries.size()>=CosmeticRoster.MAX_ENTRIES)entries.clear();
        entries.put(player,new Painted(original.copy(),signature,palette,frame,result));return result;
    }
}
