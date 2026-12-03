package ru.bloodhelper.client.discord;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

/** Local endpoints only; no TCP, bridge process, download or Discord credentials. */
final class LocalDiscordIpc {
    static DiscordIpc open() throws IOException {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.startsWith("windows")) return WindowsDiscordIpc.open();
        if (!(os.contains("linux") || os.contains("mac"))) throw new IOException("Unsupported IPC platform");
        long deadline = System.nanoTime() + 500_000_000L;
        for (Path directory : directories(System.getenv())) {
            for (int i = 0; i < 10 && System.nanoTime() < deadline; i++) {
                SocketChannel socket = SocketChannel.open(StandardProtocolFamily.UNIX);
                try {
                    socket.configureBlocking(false);
                    boolean connected = socket.connect(UnixDomainSocketAddress.of(directory.resolve("discord-ipc-" + i)));
                    while (!connected && System.nanoTime() < deadline) {
                        connected = socket.finishConnect();
                        if (!connected) LockSupport.parkNanos(1_000_000);
                    }
                    if (connected) return new Unix(socket);
                } catch (IOException | RuntimeException ignored) { /* Try the next local endpoint. */ }
                socket.close();
            }
        }
        throw new IOException("Discord IPC unavailable");
    }

    static java.util.List<Path> directories(Map<String, String> environment) {
        LinkedHashSet<Path> paths = new LinkedHashSet<>();
        for (String key : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
            String value = environment.get(key);
            if (value == null || value.isBlank()) continue;
            try { Path path = Path.of(value); if (path.isAbsolute()) paths.add(path); }
            catch (RuntimeException ignored) { }
        }
        paths.add(Path.of("/tmp"));
        return java.util.List.copyOf(paths);
    }

    private record Unix(SocketChannel channel) implements DiscordIpc {
        @Override public int read(ByteBuffer target) throws IOException { return channel.read(target); }
        @Override public void write(byte[] frame) throws IOException {
            ByteBuffer source = ByteBuffer.wrap(frame);
            long deadline = System.nanoTime() + 250_000_000L;
            while (source.hasRemaining()) {
                if (System.nanoTime() >= deadline || Thread.currentThread().isInterrupted())
                    throw new IOException("RPC write timeout");
                if (channel.write(source) == 0) {
                    LockSupport.parkNanos(1_000_000);
                }
            }
        }
        @Override public void close() throws IOException { channel.close(); }
    }
}
