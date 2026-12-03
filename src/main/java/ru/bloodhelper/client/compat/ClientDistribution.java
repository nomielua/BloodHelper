package ru.bloodhelper.client.compat;

import com.mojang.blaze3d.platform.InputConstants;

public final class ClientDistribution {
    private ClientDistribution() {}

    public static int defaultMenuKey() { return InputConstants.KEY_RSHIFT; }
    public static String defaultMenuKeyName() { return "Right Shift"; }
    public static String menuBindingId() { return "key.bloodhelper.menu"; }
}
