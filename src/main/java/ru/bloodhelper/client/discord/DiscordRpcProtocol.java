package ru.bloodhelper.client.discord;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** https://docs.discord.com/developers/topics/rpc#rpc-over-ipc */
final class DiscordRpcProtocol {
    // BloodHelper's public application ID. Players never need a developer account or token.
    static final String APPLICATION_ID = "1560978569197396022";
    static final String BLOODHELPER_IMAGE = "https://raw.githubusercontent.com/nomielua/bloodhelper-policy/9f86917f3dd57e701d9cf9a4b67843abbb62f4a9/assets/bloodhelper-logo-9d54a2cda5ae.png";
    static final int HANDSHAKE = 0, FRAME = 1, CLOSE = 2, PING = 3, PONG = 4;
    static final int MAX_PAYLOAD = 64 * 1024;
    static boolean validApplicationId(String value) {
        return value != null && value.matches("[1-9][0-9]{16,19}")
                && new java.math.BigInteger(value).bitLength() <= 64;
    }
    record Frame(int opcode, byte[] payload) {
        JsonObject json() throws IOException {
            try { return JsonParser.parseString(new String(payload, StandardCharsets.UTF_8)).getAsJsonObject(); }
            catch (RuntimeException error) { throw new IOException("Invalid RPC JSON"); }
        }
    }

    static byte[] encode(int opcode, byte[] payload) {
        if (opcode < 0 || opcode > 4 || payload.length > MAX_PAYLOAD) throw new IllegalArgumentException("RPC frame size/opcode");
        return ByteBuffer.allocate(8 + payload.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(opcode).putInt(payload.length).put(payload).array();
    }
    static byte[] encode(int opcode, JsonObject payload) {
        return encode(opcode, payload.toString().getBytes(StandardCharsets.UTF_8));
    }
    static JsonObject handshake(String id) {
        JsonObject value = new JsonObject(); value.addProperty("v", 1); value.addProperty("client_id", id); return value;
    }
    static JsonObject activity(long pid, String nonce, DiscordPresence presence) {
        JsonObject args = new JsonObject(); args.addProperty("pid", pid);
        args.add("activity", presence == null ? JsonNull.INSTANCE : presence.json());
        JsonObject value = new JsonObject(); value.addProperty("cmd", "SET_ACTIVITY");
        value.add("args", args); value.addProperty("nonce", nonce); return value;
    }
    static String string(JsonObject value, String key) {
        var member = value.get(key);
        return member != null && member.isJsonPrimitive() && member.getAsJsonPrimitive().isString() ? member.getAsString() : "";
    }

    /** Partial frames survive polls, but never longer than a fixed deadline or beyond 64 KiB. */
    static final class Reader {
        private final ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        private ByteBuffer payload;
        private int opcode;
        private long started;
        private boolean partial;

        Frame poll(DiscordIpc ipc, long now) throws IOException {
            if (partial && now - started >= 10_000_000_000L) throw new IOException("RPC partial frame timeout");
            if (payload == null) {
                int read = ipc.read(header);
                if (read < 0) throw new IOException("RPC EOF");
                if (read > 0 && !partial) { started = now; partial = true; }
                if (header.hasRemaining()) return null;
                header.flip(); opcode = header.getInt(); int size = header.getInt(); header.clear();
                if (opcode < 0 || opcode > 4 || size < 0 || size > MAX_PAYLOAD) throw new IOException("Invalid RPC frame header");
                payload = ByteBuffer.allocate(size);
            }
            if (payload.hasRemaining()) {
                int read = ipc.read(payload);
                if (read < 0) throw new IOException("RPC EOF");
                if (payload.hasRemaining()) return null;
            }
            Frame result = new Frame(opcode, payload.array());
            payload = null; partial = false; return result;
        }
    }
}
