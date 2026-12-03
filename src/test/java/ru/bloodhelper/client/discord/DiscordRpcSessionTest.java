package ru.bloodhelper.client.discord;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.discord.DiscordRpcSession.*;
import static ru.bloodhelper.client.discord.DiscordRpcProtocol.*;

class DiscordRpcSessionTest {
    private static final String ID = "123456789012345678";
    private static final DiscordPresence PRESENCE = new DiscordPresence("Version: 1.0 · Nickname: Alice", "first.test · Listening: Song");
    private final FakeDiscordIpc ipc = new FakeDiscordIpc();
    private final AtomicInteger opens = new AtomicInteger();
    private final AtomicReference<Request> desired = new AtomicReference<>(new Request(1, ID, PRESENCE, Status.OFF));
    private final DiscordRpcSession session = new DiscordRpcSession(() -> { opens.incrementAndGet(); return ipc; }, 42);

    private void ready() throws Exception {
        session.step(desired::get, 0);
        ipc.ready(); session.step(desired::get, 1);
        assertEquals("SET_ACTIVITY", ipc.lastJson().get("cmd").getAsString());
        ipc.acknowledgeLast(); session.step(desired::get, 2);
        assertEquals(Status.CONNECTED, session.status());
    }
    @Test void inactiveOrInvalidRequestsNeverOpenIpc() {
        for (Status status : new Status[]{Status.OFF, Status.STREAMER, Status.NO_WORLD, Status.STOPPED}) {
            desired.set(new Request(1, "", null, status)); session.step(desired::get, 0);
            assertEquals(status, session.status());
        }
        desired.set(new Request(1, "invalid", PRESENCE, Status.INVALID_ID)); session.step(desired::get, 0);
        assertEquals(Status.INVALID_ID, session.status()); assertEquals(0, opens.get());
    }
    @Test void handshakePrecedesPublicationAndAckConfirmsSuccess() throws Exception {
        session.step(desired::get, 0);
        assertEquals(Status.CONNECTING, session.status()); assertEquals(1, ipc.writes.size());
        assertEquals(ID, ipc.lastJson().get("client_id").getAsString());
        session.step(desired::get, 1); assertEquals(1, ipc.writes.size());
        ipc.ready(); session.step(desired::get, 2);
        assertEquals(Status.UPDATING, session.status());
        ipc.acknowledgeLast(); session.step(desired::get, 3);
        assertEquals(Status.CONNECTED, session.status()); assertEquals(1, opens.get());
    }
    @Test void disablingClearsAndClosesEvenBeforeOldActivityIsAcknowledged() throws Exception {
        session.step(desired::get, 0); ipc.ready(); session.step(desired::get, 1);
        desired.set(new Request(2, "", null, Status.OFF)); session.step(desired::get, 2);
        assertTrue(ipc.lastJson().getAsJsonObject("args").get("activity").isJsonNull());
        assertTrue(ipc.closed); assertEquals(Status.OFF, session.status());
        session.step(desired::get, 100_000_000_000L); assertEquals(1, opens.get());
    }
    @Test void disconnectAndStreamerPrivacyClearEntirePayload() throws Exception {
        ready(); desired.set(new Request(2, "", null, Status.STREAMER)); session.step(desired::get, 3);
        assertTrue(ipc.lastJson().getAsJsonObject("args").get("activity").isJsonNull());
        assertFalse(ipc.lastJson().toString().contains("Alice")); assertFalse(ipc.lastJson().toString().contains("Song"));
        assertTrue(ipc.closed);
        desired.set(new Request(3, "", null, Status.NO_WORLD)); session.step(desired::get, 4);
        assertEquals(Status.NO_WORLD, session.status()); assertEquals(1, opens.get());
    }
    @Test void ordinaryChangesKeepActivityVisibleAndCoalesceTheLatestSnapshot() throws Exception {
        ready();int count=ipc.writes.size();
        desired.set(new Request(1,ID,new DiscordPresence("Version: 1.0","second.test"),Status.OFF));
        session.step(desired::get,3);assertEquals(count,ipc.writes.size());
        desired.set(new Request(1,ID,new DiscordPresence("Version: 1.0","latest.test"),Status.OFF));
        session.step(desired::get,4);assertEquals(count,ipc.writes.size());
        session.step(desired::get,UPDATE_INTERVAL+2);
        var activity=ipc.lastJson().getAsJsonObject("args").getAsJsonObject("activity");
        assertEquals("latest.test",activity.get("state").getAsString());
        assertEquals(1,opens.get());assertFalse(ipc.closed);
        for(byte[] frame:ipc.writes)if(ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN).getInt()==FRAME)
            assertFalse(new Frame(FRAME,java.util.Arrays.copyOfRange(frame,8,frame.length)).json().getAsJsonObject("args").get("activity").isJsonNull());
    }
    @Test void privacyReductionImmediatelyReplacesPayloadWithoutAnEmptyGap() throws Exception {
        var rich=new DiscordPresence("Playing","Alice · ♫ Song","Alice",0,"Alice","public.test");
        desired.set(new Request(1,ID,rich,Status.OFF));ready();
        desired.set(new Request(1,ID,new DiscordPresence("In the main menu","Version: 1.0"),Status.OFF));
        session.step(desired::get,3);
        var activity=ipc.lastJson().getAsJsonObject("args").getAsJsonObject("activity");
        assertFalse(activity.toString().contains("Alice"));assertFalse(activity.toString().contains("Song"));
        assertFalse(activity.toString().contains("public.test"));assertEquals(1,opens.get());
    }
    @Test void unchangedSnapshotsDoNotSpamSetActivity() throws Exception {
        ready(); int count = ipc.writes.size();
        for (int i = 3; i < 100; i++) session.step(desired::get, i * 1_000_000L);
        assertEquals(count, ipc.writes.size());
    }
    @Test void missingReadyAndWrongNonceHaveBoundedTimeouts() throws Exception {
        session.step(desired::get, 0); session.step(desired::get, RESPONSE_TIMEOUT);
        assertTrue(ipc.closed); assertEquals(Status.RETRYING, session.status());
        var other = new FakeDiscordIpc(); var state = new DiscordRpcSession(() -> other, 42);
        state.step(desired::get, 0); other.ready(); state.step(desired::get, 1);
        other.json("{\"cmd\":\"SET_ACTIVITY\",\"nonce\":\"wrong\"}");
        state.step(desired::get, 2); assertEquals(Status.UPDATING, state.status());
        state.step(desired::get, RESPONSE_TIMEOUT + 1); assertTrue(other.closed);
        assertEquals(Status.RETRYING, state.status());
    }
    @Test void retryBackoffIsBoundedAndRepeatedOpenFailuresIncreaseDelay() {
        AtomicInteger attempts = new AtomicInteger();
        var state = new DiscordRpcSession(() -> { attempts.incrementAndGet(); throw new IOException("absent"); }, 42);
        state.step(desired::get, 0); state.step(desired::get, 999_999_999L); assertEquals(1, attempts.get());
        state.step(desired::get, 1_000_000_000L); assertEquals(2, attempts.get());
        state.step(desired::get, 2_999_999_999L); assertEquals(2, attempts.get());
        state.step(desired::get, 3_000_000_000L); assertEquals(3, attempts.get());
        assertEquals(10_000_000_000L, retryDelay(1000));
    }
    @Test void successfulHandshakeAloneDoesNotResetErrorBackoff() {
        AtomicInteger attempts = new AtomicInteger();
        var state = new DiscordRpcSession(() -> {
            attempts.incrementAndGet();
            var rejected = new FakeDiscordIpc(); rejected.ready();
            rejected.json("{\"cmd\":\"SET_ACTIVITY\",\"evt\":\"ERROR\"}");
            return rejected;
        }, 42);
        state.step(desired::get, 0); assertEquals(1, attempts.get());
        state.step(desired::get, 1_000_000_000L); assertEquals(2, attempts.get());
        state.step(desired::get, 2_000_000_000L); assertEquals(2, attempts.get());
        state.step(desired::get, 3_000_000_000L); assertEquals(3, attempts.get());
    }
    @Test void newApplicationIdDoesNotInheritOldReconnectDelay() {
        AtomicInteger attempts = new AtomicInteger();
        var state = new DiscordRpcSession(() -> { attempts.incrementAndGet(); throw new IOException("absent"); }, 42);
        state.step(desired::get, 0);
        desired.set(new Request(2, "223456789012345678", PRESENCE, Status.OFF)); state.step(desired::get, 1);
        assertEquals(2, attempts.get());
    }
    @Test void newGenerationClearsOldPipeEvenIfDisableAndReenableHappenBetweenPolls() throws Exception {
        var replacement = new FakeDiscordIpc();
        var state = new DiscordRpcSession(() -> opens.getAndIncrement() == 0 ? ipc : replacement, 42);
        state.step(desired::get, 0); ipc.ready(); state.step(desired::get, 1);
        desired.set(new Request(3, ID, new DiscordPresence("Version: 1.0 · Nickname: Bob", "new.test"), Status.OFF));
        state.step(desired::get, 2);
        assertTrue(ipc.closed); assertTrue(ipc.lastJson().getAsJsonObject("args").get("activity").isJsonNull());
        assertEquals(ID, replacement.lastJson().get("client_id").getAsString());
        replacement.ready(); state.step(desired::get, 3);
        assertFalse(replacement.lastJson().toString().contains("Alice"));
        assertTrue(replacement.lastJson().toString().contains("Bob"));
    }
    @Test void disablingDuringOpenPreventsHandshakeOrPublication() {
        var state = new DiscordRpcSession(() -> {
            desired.set(new Request(2, "", null, Status.OFF)); return ipc;
        }, 42);
        state.step(desired::get, 0);
        assertTrue(ipc.closed); assertEquals(0, ipc.writes.size());
    }
    @Test void serverPingGetsExactPongWithoutAnyMediaCommand() throws Exception {
        ready(); byte[] payload = "ping-data".getBytes(StandardCharsets.UTF_8);
        ipc.bytes(encode(PING, payload)); session.step(desired::get, 3);
        assertArrayEquals(encode(PONG, payload), ipc.writes.getLast());
    }
    @Test void missingPongClosesAnOtherwiseIdlePipe() throws Exception {
        ready(); session.step(desired::get, 15_000_000_001L);
        assertEquals(PING, ByteBuffer.wrap(ipc.writes.getLast()).order(ByteOrder.LITTLE_ENDIAN).getInt());
        session.step(desired::get, 15_000_000_001L + RESPONSE_TIMEOUT);
        assertTrue(ipc.closed); assertEquals(Status.RETRYING, session.status());
    }
    @Test void rpcErrorEofAndWriteFailureCloseAndRetry() throws Exception {
        ready(); ipc.json("{\"cmd\":\"SET_ACTIVITY\",\"evt\":\"ERROR\",\"data\":{\"message\":\"private\"}}");
        session.step(desired::get, 3); assertTrue(ipc.closed); assertEquals(Status.RETRYING, session.status());
        for (boolean eof : new boolean[]{true, false}) {
            var broken = new FakeDiscordIpc(); broken.eof = eof; broken.failWrites = !eof;
            var state = new DiscordRpcSession(() -> broken, 42); state.step(desired::get, 0);
            assertTrue(broken.closed); assertEquals(Status.RETRYING, state.status());
        }
    }
    @Test void shutdownClearsAndClosesWithoutWaitingForReply() throws Exception {
        ready(); session.close();
        assertTrue(ipc.closed); assertEquals(Status.STOPPED, session.status());
        assertTrue(ipc.lastJson().getAsJsonObject("args").get("activity").isJsonNull());
        int writes = ipc.writes.size(); session.close(); assertEquals(writes, ipc.writes.size());
        session.step(desired::get, 100_000_000_000L); assertEquals(1, opens.get());
    }
    @Test void serviceClosedBeforeEnableNeverStartsAndIgnoresLateDisconnect() {
        var service = new DiscordPresenceService(session);
        service.update(null, Status.OFF); service.close(); service.disconnected();
        service.update(PRESENCE, Status.OFF);
        assertEquals(Status.STOPPED, service.status()); assertEquals(0, opens.get());
    }
    @Test void serviceUsesBloodHelperWithoutAnyApplicationSetting() throws Exception {
        var frames = new java.util.concurrent.LinkedBlockingQueue<byte[]>();
        var closed = new java.util.concurrent.CountDownLatch(1);
        DiscordIpc endpoint = new DiscordIpc() {
            public int read(ByteBuffer target) { return 0; }
            public void write(byte[] frame) { frames.add(frame.clone()); }
            public void close() { closed.countDown(); }
        };
        var service = new DiscordPresenceService(new DiscordRpcSession(() -> endpoint, 42));
        try {
            service.update(PRESENCE, Status.OFF);
            byte[] frame = frames.poll(2, java.util.concurrent.TimeUnit.SECONDS);
            assertNotNull(frame, "The service should connect without manual configuration");
            assertEquals(HANDSHAKE, ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN).getInt());
            var json = new Frame(HANDSHAKE, java.util.Arrays.copyOfRange(frame, 8, frame.length)).json();
            assertEquals("1560978569197396022", json.get("client_id").getAsString());
        } finally { service.close(); }
        assertTrue(closed.await(2, java.util.concurrent.TimeUnit.SECONDS));
    }

}
