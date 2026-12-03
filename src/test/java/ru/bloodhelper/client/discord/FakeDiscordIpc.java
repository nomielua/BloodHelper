package ru.bloodhelper.client.discord;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** In-memory transport only. No Discord, native APIs, threads, clocks or sleeps. */
final class FakeDiscordIpc implements DiscordIpc {
    final ArrayDeque<Byte> incoming = new ArrayDeque<>();
    final List<byte[]> writes = new ArrayList<>();
    int chunk = Integer.MAX_VALUE;
    boolean closed, failWrites, eof;
    void bytes(byte[] bytes) { for (byte value : bytes) incoming.add(value); }
    void json(String value) { bytes(DiscordRpcProtocol.encode(DiscordRpcProtocol.FRAME, value.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
    void ready() { json("{\"cmd\":\"DISPATCH\",\"evt\":\"READY\",\"data\":{}}"); }
    void acknowledgeLast() throws IOException {
        String nonce = DiscordRpcProtocol.string(lastJson(), "nonce");
        json("{\"cmd\":\"SET_ACTIVITY\",\"nonce\":\"" + nonce + "\",\"data\":null,\"evt\":null}");
    }
    JsonObject lastJson() throws IOException {
        byte[] frame = writes.getLast();
        return new DiscordRpcProtocol.Frame(1, java.util.Arrays.copyOfRange(frame, 8, frame.length)).json();
    }
    @Override public int read(ByteBuffer target) {
        if (incoming.isEmpty()) return eof ? -1 : 0;
        int count = Math.min(chunk, Math.min(target.remaining(), incoming.size()));
        for (int i = 0; i < count; i++) target.put(incoming.remove());
        return count;
    }
    @Override public void write(byte[] frame) throws IOException {
        if (closed || failWrites) throw new IOException("fake write failure");
        writes.add(frame.clone());
    }
    @Override public void close() { closed = true; }
}
