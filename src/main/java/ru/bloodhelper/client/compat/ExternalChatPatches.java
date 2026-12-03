package ru.bloodhelper.client.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;

/** Optional bridge to the installed original Chat Patches; no copied implementation. */
public final class ExternalChatPatches {
    private static Boolean installed;
    private static boolean inspected;
    private static Field config, restoredTag;
    private static Method restoring, screen, save;
    private ExternalChatPatches() {}
    public static boolean loaded() {
        if (installed == null) installed = FabricLoader.getInstance().isModLoaded("chatpatches");
        return installed;
    }
    private static void initialize() {
        if (inspected || !loaded()) return;
        inspected = true;
        try {
            Class<?> log = Class.forName("obro1961.chatpatches.ChatLog");
            restoring = log.getMethod("isRestoring");
            restoredTag = log.getField("RESTORED_INDICATOR");
            config = Class.forName("obro1961.chatpatches.ChatPatches").getField("config");
            Class<?> type = config.getType();
            screen = type.getMethod("getConfigScreen", Screen.class);
            save = type.getMethod("serialize");
        } catch (ReflectiveOperationException | LinkageError error) {
            LoggerFactory.getLogger("BloodHelper").warn("Chat Patches settings integration unavailable", error);
        }
    }
    public static boolean restoring(Object tag) {
        initialize();
        try {
            return restoredTag != null && tag != null && tag.equals(restoredTag.get(null))
                    || restoring != null && Boolean.TRUE.equals(restoring.invoke(null));
        } catch (ReflectiveOperationException | LinkageError ignored) { return false; }
    }
    public static boolean settingsAvailable() { initialize(); return screen != null && save != null; }
    public static boolean option(String name, boolean fallback) {
        initialize();
        try { return config == null ? fallback : config.getType().getField(name).getBoolean(config.get(null)); }
        catch (ReflectiveOperationException | LinkageError ignored) { return fallback; }
    }
    public static void setOption(String name, boolean value) {
        initialize();
        try {
            if (config != null && save != null) {
                config.getType().getField(name).setBoolean(config.get(null), value);
                save.invoke(null);
            }
        } catch (ReflectiveOperationException | LinkageError error) {
            LoggerFactory.getLogger("BloodHelper").warn("Cannot update Chat Patches option {}", name, error);
        }
    }
    public static void openSettings(Screen parent) {
        if (!settingsAvailable()) return;
        try {
            Object result = screen.invoke(config.get(null), parent);
            if (result instanceof Screen settings) Minecraft.getInstance().gui.setScreen(settings);
        } catch (ReflectiveOperationException | LinkageError error) {
            LoggerFactory.getLogger("BloodHelper").warn("Cannot open Chat Patches settings", error);
        }
    }
}
