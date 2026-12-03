package ru.bloodhelper.client.modules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.config.ClientConfig;
import ru.bloodhelper.client.config.CombatHudSettings;
import ru.bloodhelper.client.gui.HudEditorScreen;
import ru.bloodhelper.client.hud.HudWidgets;

/** Selects an overlay at render/edit time; normal HUD configuration is never rewritten. */
public final class CombatHudModule {
    private static ClientConfig preparedConfig;
    private static CombatHudSettings preparedSettings;
    private static boolean previousCombat;
    private CombatHudModule() { }
    public static boolean beginFrame(ClientConfig c) {
        boolean combat = combatLayout(c);
        if (combat && (!previousCombat || preparedConfig != c || preparedSettings != c.combatHud)) {
            int before = c.combatHud.layout.size();
            prepareLayout(c);
            if (before != c.combatHud.layout.size()) BloodHelperClient.saveConfig();
        }
        preparedConfig = c; preparedSettings = c.combatHud; previousCombat = combat;
        return combat;
    }
    public static boolean combatLayout(ClientConfig c) {
        if (Minecraft.getInstance().gui.screen() instanceof HudEditorScreen editor) return editor.combatLayout();
        return c.combatLayoutEnabled() && CombatStateModule.active();
    }
    public static boolean compactMusic(ClientConfig c) {
        return c.music.compact || combatLayout(c) && c.combatHud.compactMusic;
    }
    public static CombatHudSettings.Pose pose(String key, ClientConfig.HudPosition normal,
                                               String alignment, boolean bottom, ClientConfig c) {
        return c.combatHud.ensure(key, normal, alignment, bottom);
    }
    public static HudWidgets.Widget editableWidget(String key, ClientConfig c) {
        var normal = HudWidgets.get(key, c);
        if (!combatLayout(c)) return normal;
        var pose = pose(key, normal.position(), normal.alignment(), normal.bottom(), c);
        return new HudWidgets.Widget(key, normal.title(), pose.position, pose.alignment, pose.bottom);
    }
    public static void prepareLayout(ClientConfig c) {
        // This runs when opening the editor, not in each rendered frame.
        for (var widget : HudWidgets.all(c)) pose(widget.key(), widget.position(), widget.alignment(), widget.bottom(), c);
    }
    public static void openCombatEditor(Screen parent) {
        prepareLayout(BloodHelperClient.config());
        Minecraft.getInstance().gui.setScreen(new HudEditorScreen(parent, true));
    }
    public static void resetCombatLayout() {
        var c = BloodHelperClient.config();
        c.combatHud.layout.clear();
        prepareLayout(c);
        BloodHelperClient.saveConfig();
    }
}
