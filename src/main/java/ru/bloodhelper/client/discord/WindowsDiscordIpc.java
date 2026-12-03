package ru.bloodhelper.client.discord;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Synchronous NOWAIT polling on our worker, not overlapped I/O. Uses Minecraft's existing JNA. */
final class WindowsDiscordIpc implements DiscordIpc {
    public interface Kernel extends StdCallLibrary {
        Pointer CreateFileW(WString name, int access, int share, Pointer security, int disposition, int flags, Pointer template);
        boolean SetNamedPipeHandleState(Pointer pipe, IntByReference mode, Pointer count, Pointer timeout);
        boolean ReadFile(Pointer pipe, byte[] bytes, int count, IntByReference read, Pointer overlapped);
        boolean WriteFile(Pointer pipe, byte[] bytes, int count, IntByReference written, Pointer overlapped);
        boolean CloseHandle(Pointer handle);
    }
    private static final class Api { static final Kernel KERNEL = Native.load("kernel32", Kernel.class); }
    private Pointer handle;
    private final byte[] buffer = new byte[8192];
    private final IntByReference transferred = new IntByReference();
    private WindowsDiscordIpc(Pointer handle) { this.handle = handle; }

    static DiscordIpc open() throws IOException {
        for (int i = 0; i < 10; i++) {
            // OPEN_EXISTING: no file is ever created. No WaitNamedPipe (busy pipes fail immediately).
            Pointer handle = Api.KERNEL.CreateFileW(new WString("\\\\?\\pipe\\discord-ipc-" + i),
                    0xC0000000, 0, null, 3, 0, null);
            if (handle == null || Pointer.nativeValue(handle) == -1L) continue;
            // PIPE_READMODE_BYTE | PIPE_NOWAIT: both ReadFile and WriteFile return without waiting.
            if (Api.KERNEL.SetNamedPipeHandleState(handle, new IntByReference(1), null, null))
                return new WindowsDiscordIpc(handle);
            Api.KERNEL.CloseHandle(handle);
        }
        throw new IOException("Discord named pipe unavailable");
    }
    @Override public int read(ByteBuffer target) throws IOException {
        if (handle == null) return -1;
        int size = Math.min(target.remaining(), buffer.length);
        if (size == 0) return 0;
        transferred.setValue(0);
        if (!Api.KERNEL.ReadFile(handle, buffer, size, transferred, null)) {
            int error = Native.getLastError();
            if (error == 232) return 0; // ERROR_NO_DATA on a nonblocking pipe; heartbeat detects dead peers.
            if (error == 109 || error == 233) return -1;
            throw new IOException("Discord pipe read failed (" + error + ")");
        }
        int count = transferred.getValue(); target.put(buffer, 0, count); return count;
    }
    @Override public void write(byte[] frame) throws IOException {
        if (handle == null) throw new IOException("Discord pipe closed");
        transferred.setValue(0);
        // Discord requires a single write containing the entire header + payload.
        if (!Api.KERNEL.WriteFile(handle, frame, frame.length, transferred, null) || transferred.getValue() != frame.length)
            throw new IOException("Discord pipe write incomplete");
    }
    @Override public void close() {
        if (handle != null) { Api.KERNEL.CloseHandle(handle); handle = null; }
    }
}
