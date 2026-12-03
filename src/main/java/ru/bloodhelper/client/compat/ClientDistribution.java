package ru.bloodhelper.client.compat;

import org.lwjgl.glfw.GLFW;

public final class ClientDistribution {
    private ClientDistribution() {}

    public static int defaultMenuKey() { return GLFW.GLFW_KEY_RIGHT_SHIFT; }
    public static String defaultMenuKeyName() { return "Right Shift"; }
    public static String menuBindingId() { return "key.bloodhelper.menu"; }
}
