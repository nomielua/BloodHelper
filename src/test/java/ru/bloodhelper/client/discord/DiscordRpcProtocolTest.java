package ru.bloodhelper.client.discord;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.discord.DiscordRpcProtocol.*;

class DiscordRpcProtocolTest {
    @Test void protocolIdsAreUnsignedSnowflakes() {
        assertTrue(validApplicationId(APPLICATION_ID));
        assertTrue(validApplicationId("18446744073709551615"));
        for (String id : new String[]{"", "0", "123", "012345678901234567", "18446744073709551616",
                "123456789012345678901", "token.fake.secret", "https://discord.com"})
            assertFalse(validApplicationId(id), id);
        assertFalse(validApplicationId(null));
    }
    @Test void headerIsLittleEndianAndLengthCountsUtf8Bytes() throws Exception {
        byte[] body = "{\"state\":\"Привет😀\"}".getBytes(StandardCharsets.UTF_8);
        byte[] frame = encode(FRAME, body);
        ByteBuffer header = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(FRAME, header.getInt()); assertEquals(body.length, header.getInt());
        var ipc = new FakeDiscordIpc(); ipc.bytes(frame);
        assertEquals("Привет😀", new Reader().poll(ipc, 0).json().get("state").getAsString());
    }
    @Test void fragmentedAndCoalescedFramesAreDecodedWithoutLosingBytes() throws Exception {
        var ipc = new FakeDiscordIpc(); ipc.chunk = 1;
        ipc.bytes(encode(PING, new byte[]{7, 8, 9})); ipc.bytes(encode(PONG, new byte[]{2}));
        Reader reader = new Reader(); java.util.List<Frame> frames = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) { Frame frame = reader.poll(ipc, i); if (frame != null) frames.add(frame); }
        assertEquals(2, frames.size()); assertEquals(PING, frames.getFirst().opcode());
        assertArrayEquals(new byte[]{7, 8, 9}, frames.getFirst().payload());
        assertArrayEquals(new byte[]{2}, frames.getLast().payload());
    }
    @Test void negativeOversizedOrUnknownHeadersAreRejectedBeforeAllocation() {
        for (int[] pair : new int[][]{{1, -1}, {1, MAX_PAYLOAD + 1}, {5, 1}}) {
            var ipc = new FakeDiscordIpc();
            ipc.bytes(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(pair[0]).putInt(pair[1]).array());
            assertThrows(IOException.class, () -> new Reader().poll(ipc, 0));
        }
    }
    @Test void partialReadHasDeadlineButIdleConnectionDoesNot() throws Exception {
        var ipc = new FakeDiscordIpc(); Reader reader = new Reader();
        assertNull(reader.poll(ipc, 0)); assertNull(reader.poll(ipc, 100_000_000_000L));
        ipc.bytes(new byte[]{1}); assertNull(reader.poll(ipc, 100_000_000_000L));
        assertThrows(IOException.class, () -> reader.poll(ipc, 110_000_000_000L));
    }
    @Test void eofAndMalformedJsonAreErrors() {
        var ipc = new FakeDiscordIpc(); ipc.eof = true;
        assertThrows(IOException.class, () -> new Reader().poll(ipc, 0));
        assertThrows(IOException.class, () -> new Frame(FRAME, "[]".getBytes(StandardCharsets.UTF_8)).json());
    }
    @Test void clearIsExplicitJsonNullAndUsesTheGamePid() {
        var clear = activity(42, "nonce", null);
        assertEquals("SET_ACTIVITY", clear.get("cmd").getAsString());
        assertEquals(42, clear.getAsJsonObject("args").get("pid").getAsLong());
        assertTrue(clear.getAsJsonObject("args").get("activity").isJsonNull());
        assertEquals("nonce", clear.get("nonce").getAsString());
        assertEquals(1, handshake("123456789012345678").get("v").getAsInt());
        assertEquals(2, handshake("123456789012345678").size());
    }
    @Test void unixPathsUseDocumentedOrderAndIgnoreRelativeInputs() {
        assertEquals(java.util.List.of(java.nio.file.Path.of("/run/user/42"), java.nio.file.Path.of("/custom"), java.nio.file.Path.of("/tmp")),
                LocalDiscordIpc.directories(Map.of("XDG_RUNTIME_DIR", "/run/user/42", "TMPDIR", "/custom", "TMP", "relative", "TEMP", "/custom")));
    }
}
