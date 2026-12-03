package ru.bloodhelper.client.notifications;

import com.sun.jna.Native;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesktopNotificationTest {
    @Test void hostileTextRemainsLiteralDataAndControlsAreRemoved() {
        String hostile = "$(Start-Process example); <tag> & \"quote\" 'quote' \\ file\n\r\0\u202E";
        var message = new DesktopNotification("BLOODHELPER", hostile, false);
        assertEquals("$(Start-Process example); <tag> & \"quote\" 'quote' \\ file", message.body());
        assertFalse(message.sound());
    }

    @Test void nativeBuffersAreBoundedWithoutSplittingSurrogates() {
        var message = new DesktopNotification("x".repeat(62) + "🎵", "x".repeat(254) + "🎵", true);
        assertEquals(62, message.title().length()); assertEquals(254, message.body().length());
        assertEquals("", new DesktopNotification(null, null, false).body());
        assertEquals("abc", DesktopNotification.plain("a\ud800b\udc00c", 63));
        assertEquals("Привет 🎵", DesktopNotification.plain("Привет 🎵", 63));
    }

    @Test void win32StructureKeepsWindowsWcharWidthOnEveryTestPlatform() {
        var data = new WindowsNotificationBackend.NoticeData();
        assertEquals(Native.POINTER_SIZE == 8 ? 976 : 956, data.size());
        assertEquals(data.size(), data.cbSize);
        assertEquals(128, data.szTip.length); assertEquals(64, data.szInfoTitle.length);
        assertEquals(256, data.szInfo.length);
    }
}
