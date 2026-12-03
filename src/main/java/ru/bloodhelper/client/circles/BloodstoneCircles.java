package ru.bloodhelper.client.circles;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;
import ru.bloodhelper.client.BloodHelperClient;
public final class BloodstoneCircles {
    private static final IconTextRewriter REWRITE=new IconTextRewriter(LoadedGlyphColors::resolve);
    private static final boolean EXTERNAL=FabricLoader.getInstance().isModLoaded("oldiconsbloodstone")||FabricLoader.getInstance().isModLoaded("bloodstonecircles");
    private BloodstoneCircles(){}
    public static Component rewrite(Component input,boolean tab){
        var c=BloodHelperClient.config().bloodstoneCircles;
        return c.enabled&&!EXTERNAL&&(tab?c.tab:c.nameplates)?REWRITE.rewrite(input):input;
    }
}
