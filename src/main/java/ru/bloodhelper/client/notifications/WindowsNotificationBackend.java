package ru.bloodhelper.client.notifications;

import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.win32.StdCallLibrary;

/** Native banners, through the JNA already shipped with Minecraft. No shell or app registration. */
final class WindowsNotificationBackend implements DesktopNotificationService.Backend {
    private static final int NIM_ADD = 0, NIM_MODIFY = 1, NIM_DELETE = 2, NIM_SETVERSION = 4;
    private static final int NIF_ICON = 2, NIF_TIP = 4, NIF_INFO = 16, NIF_REALTIME = 64;
    private static final int NIIF_INFO = 1, NIIF_NOSOUND = 16, NIIF_RESPECT_QUIET_TIME = 128;
    private NoticeData icon;

    public interface Shell extends StdCallLibrary { boolean Shell_NotifyIconW(int message, NoticeData data); }
    public interface User extends StdCallLibrary {
        Pointer GetForegroundWindow();
        Pointer LoadIconW(Pointer instance, Pointer name);
    }
    private static final class NativeApi {
        static final Shell SHELL = Native.load("shell32", Shell.class);
        static final User USER = Native.load("user32", User.class);
    }

    @Structure.FieldOrder({"cbSize", "hWnd", "uID", "uFlags", "uCallbackMessage", "hIcon", "szTip",
            "dwState", "dwStateMask", "szInfo", "uVersion", "szInfoTitle", "dwInfoFlags", "guidItem", "hBalloonIcon"})
    public static final class NoticeData extends Structure {
        public int cbSize;
        public Pointer hWnd;
        public int uID = 0x4248;
        public int uFlags, uCallbackMessage;
        public Pointer hIcon;
        public short[] szTip = new short[128];
        public int dwState, dwStateMask;
        public short[] szInfo = new short[256];
        public int uVersion;
        public short[] szInfoTitle = new short[64];
        public int dwInfoFlags;
        public byte[] guidItem = new byte[16];
        public Pointer hBalloonIcon;
        public NoticeData() { cbSize = size(); }
    }

    @Override public boolean supported() { return Platform.isWindows(); }
    @Override public boolean foreground(long window) {
        return Pointer.nativeValue(NativeApi.USER.GetForegroundWindow()) == window;
    }

    @Override public boolean show(long window, DesktopNotification notification) {
        if (foreground(window)) return false;
        if (icon != null && Pointer.nativeValue(icon.hWnd) != window) clear();
        if (icon == null) {
            NoticeData next = new NoticeData();
            next.hWnd = new Pointer(window);
            next.hIcon = NativeApi.USER.LoadIconW(null, Pointer.createConstant(32512)); // shared IDI_APPLICATION
            next.uFlags = NIF_ICON | NIF_TIP;
            copy("BLOODHELPER", next.szTip);
            if (!NativeApi.SHELL.Shell_NotifyIconW(NIM_ADD, next)) return false;
            icon = next;
            next.uVersion = 4;
            NativeApi.SHELL.Shell_NotifyIconW(NIM_SETVERSION, next);
        }
        icon.uFlags = NIF_INFO | NIF_REALTIME;
        icon.dwInfoFlags = NIIF_INFO | NIIF_RESPECT_QUIET_TIME | (notification.sound() ? 0 : NIIF_NOSOUND);
        copy(notification.title(), icon.szInfoTitle);
        copy(notification.body(), icon.szInfo);
        // NIF_REALTIME prevents Windows from replaying stale combat alerts from its own queue.
        if (NativeApi.SHELL.Shell_NotifyIconW(NIM_MODIFY, icon)) return true;
        clear(); return false;
    }

    @Override public void clear() {
        if (icon == null) return;
        NoticeData previous = icon; icon = null;
        NativeApi.SHELL.Shell_NotifyIconW(NIM_DELETE, previous);
    }
    private static void copy(String value, short[] target) {
        // WCHAR is always UTF-16, including when protocol/layout tests run on Linux (wchar_t=4).
        java.util.Arrays.fill(target, (short)0);
        for (int i = 0; i < Math.min(value.length(), target.length - 1); i++) target[i] = (short)value.charAt(i);
    }
}
