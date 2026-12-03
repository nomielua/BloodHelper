package ru.bloodhelper.client.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.BloodHelperClient;

/** Controls the original mods; never reimplements their measurement or rendering. */
public final class ExternalHudMods {
    private static final boolean ADVANCED = true;
    private static boolean initialized, appleReady, reachReady;
    private static Field appleInstance, reachEnabled;
    private static Field[] appleOptions;
    private static Object reachInstance;
    private static Method reachScreen;
    private static String reachError = "";
    private ExternalHudMods() {}

    // Called after all client entrypoints, so native configuration is already loaded.
    public static void initialize() {
        if (initialized) return;
        initialized = true;
        try {
            if (FabricLoader.getInstance().isModLoaded("appleskin")) {
                Class<?> config = Class.forName("squeek.appleskin.ModConfig");
                appleInstance = config.getField("INSTANCE");
                String[] names = {"showSaturationHudOverlay", "showFoodExhaustionHudUnderlay",
                        "showFoodValuesHudOverlay", "showFoodHealthHudOverlay", "showFoodValuesInTooltip",
                        "showFoodValuesInTooltipAlways", "showFoodValuesHudOverlayWhenOffhand",
                        "showVanillaAnimationsOverlay"};
                appleOptions = new Field[names.length];
                for (int i = 0; i < names.length; i++) appleOptions[i] = config.getField(names[i]);
                appleReady = true;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger("BloodHelper").warn("Cannot connect to AppleSkin configuration", e);
        }
        try {
            if (FabricLoader.getInstance().isModLoaded(ADVANCED ? "advanced_reach_display" : "reach_display")) {
                String prefix = ADVANCED ? "net.blueskiez77.reach_display.config." : "net.wolren.reach_display.config.";
                Class<?> config = Class.forName(prefix + "DisplayConfig");
                reachEnabled = config.getField("enabled");
                reachInstance = ADVANCED ? config.getField("INSTANCE").get(null) : null;
                reachScreen = ADVANCED
                        ? Class.forName(prefix + "ConfigGUI").getMethod("create", Screen.class)
                        : Class.forName("eu.midnightdust.lib.config.MidnightConfig").getMethod("getScreen", Screen.class, String.class);
                reachReady = true;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            reachError = e.getClass().getSimpleName();
            LoggerFactory.getLogger("BloodHelper").warn("Cannot connect to {}", reachName(), e);
        }
        tick();
    }

    public static String reachName() { return ADVANCED ? "Advanced Reach Display" : "Reach Display"; }
    public static boolean reachAvailable() { return reachReady; }
    public static String reachStatus(boolean ru) {
        if (!reachError.isEmpty()) return ru ? "Ошибка подключения: " + reachError : "Integration error: " + reachError;
        return reachReady ? (ru ? "Оригинальный мод подключён" : "Original mod connected")
                : (ru ? "Нужны мод и его библиотеки из комплекта для этой версии" : "Install the mod and libraries from this version's bundle");
    }
    public static String appleStatus(boolean ru) {
        return appleReady ? (ru ? "AppleSkin встроен и подключён" : "Bundled AppleSkin connected")
                : (ru ? "AppleSkin не подключён — проверь журнал запуска" : "AppleSkin unavailable — check the startup log");
    }

    public static void tick() {
        if (!initialized) return;
        var config = BloodHelperClient.config(); // Includes the remote safe-mode policy.
        if (appleReady) try {
            Object target = appleInstance.get(null);
            if (target != null) {
                var a = config.saturation;
                boolean[] values = {a.enabled, a.enabled && a.exhaustion, a.enabled && a.foodPreview,
                        a.enabled && a.healthPreview, a.enabled && a.tooltips, a.tooltipsAlways,
                        a.offhand, a.enabled};
                for (int i = 0; i < values.length; i++)
                    if (appleOptions[i].getBoolean(target) != values[i]) appleOptions[i].setBoolean(target, values[i]);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            appleReady = false;
            LoggerFactory.getLogger("BloodHelper").warn("AppleSkin configuration changed unexpectedly", e);
        }
        if (reachReady) try {
            boolean enabled = config.reachDisplay.enabled;
            if (reachEnabled.getBoolean(reachInstance) != enabled) reachEnabled.setBoolean(reachInstance, enabled);
        } catch (ReflectiveOperationException | LinkageError e) {
            reachReady = false;
            reachError = e.getClass().getSimpleName();
            LoggerFactory.getLogger("BloodHelper").warn("Reach Display configuration changed unexpectedly", e);
        }
    }

    public static void openReachSettings(Screen parent) {
        if (!reachReady) return;
        try {
            Object screen = ADVANCED ? reachScreen.invoke(null, parent) : reachScreen.invoke(null, parent, "reach_display");
            if (screen instanceof Screen settings) Minecraft.getInstance().gui.setScreen(settings);
        } catch (ReflectiveOperationException | LinkageError e) {
            reachError = e.getClass().getSimpleName();
            LoggerFactory.getLogger("BloodHelper").warn("Cannot open {} settings", reachName(), e);
        }
    }
}
