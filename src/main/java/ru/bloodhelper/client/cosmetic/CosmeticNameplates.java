package ru.bloodhelper.client.cosmetic;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import ru.bloodhelper.client.modules.StreamerMode;

public final class CosmeticNameplates {
    private CosmeticNameplates() {}
    private static boolean nameChar(char c) { return c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='0'&&c<='9'||c=='_'; }
    public static net.minecraft.util.FormattedCharSequence recolor(net.minecraft.util.FormattedCharSequence sequence) {
        var original=Component.empty();
        sequence.accept((index,style,point)->{original.append(Component.literal(new String(Character.toChars(point))).setStyle(style));return true;});
        Component colored=recolor(original);
        java.util.List<net.minecraft.util.FormattedCharSequence> runs=new java.util.ArrayList<>();
        colored.visit((style,text)->{runs.add(net.minecraft.util.FormattedCharSequence.forward(text,style));return java.util.Optional.empty();},net.minecraft.network.chat.Style.EMPTY);
        return net.minecraft.util.FormattedCharSequence.composite(runs);
    }
    public static Component recolor(Component text) {
        var mc = Minecraft.getInstance();
        if (mc.getConnection() == null || StreamerMode.hideNickname() || StreamerMode.hideNametags()) return text;
        // NameTagSubmit lacks an entity reference. Restrict lookup to complete, online player names.
        String plain = text.getString();
        for (int index=0;index<plain.length();) {
            int start=index;
            while(index<plain.length() && nameChar(plain.charAt(index))) index++;
            if(index==start) { index++; continue; }
            if(index-start>16) continue;
            String name=plain.substring(start,index);
            var info=mc.getConnection().getPlayerInfo(name);
            if(info==null) continue;
            var palette=CosmeticNames.palette(info.getProfile().id(),name,false);
            if(palette.isPresent()) text=CosmeticNameText.color(text,name,palette.get(),System.currentTimeMillis());
        }
        return text;
    }
}
