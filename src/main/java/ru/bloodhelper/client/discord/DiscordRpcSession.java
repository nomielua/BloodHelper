package ru.bloodhelper.client.discord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

import static ru.bloodhelper.client.discord.DiscordRpcProtocol.*;

/** Deterministic single-worker state machine: injected clock, connector and desired snapshot. */
final class DiscordRpcSession implements AutoCloseable {
    static final long RESPONSE_TIMEOUT = 15_000_000_000L;
    static final long UPDATE_INTERVAL = 5_000_000_000L;
    enum Status { OFF, INVALID_ID, STREAMER, NO_WORLD, CONNECTING, UPDATING, CONNECTED, RETRYING, STOPPED }
    record Request(long generation, String applicationId, DiscordPresence presence, Status inactiveStatus) {
        boolean active() { return presence != null && validApplicationId(applicationId); }
    }
    private final DiscordIpc.Connector connector;
    private final long pid;
    private DiscordIpc ipc;
    private Reader reader;
    private String applicationId = "", pendingNonce;
    private long generation, nonce, responseDeadline, retryAt, nextPublish, nextPing, pongDeadline, nextRefresh;
    private int failures;
    private boolean ready, closed;
    private byte[] expectedPong;
    private DiscordPresence sent;
    private volatile Status status = Status.OFF;

    DiscordRpcSession(DiscordIpc.Connector connector, long pid) { this.connector = connector; this.pid = pid; }
    Status status() { return status; }

    void step(Supplier<Request> desired, long now) {
        if (closed) return;
        Request request = desired.get();
        try {
            if (ipc != null && (!request.active() || !sameConnection(request))) {
                clearAndClose(); retryAt = 0; failures = 0;
            }
            if (!request.active()) { status = request.inactiveStatus(); return; }
            if (ipc == null) {
                if (!sameConnection(request)) {
                    retryAt = 0; failures = 0;
                    applicationId = request.applicationId(); generation = request.generation();
                }
                if (now < retryAt) return;
                status = Status.CONNECTING;
                ipc = connector.open();
                applicationId = request.applicationId(); generation = request.generation();
                // Disable/disconnect may have happened while an endpoint was being opened.
                if (!desired.get().active() || !sameConnection(desired.get())) { clearAndClose(); return; }
                reader = new Reader(); ready = false;
                ipc.write(encode(HANDSHAKE, handshake(applicationId)));
                responseDeadline = now + RESPONSE_TIMEOUT;
            }
            // A malicious/noisy local endpoint cannot monopolize the worker or grow an unbounded queue.
            for (int i = 0; i < 16; i++) {
                var frame = reader.poll(ipc, now);
                if (frame == null) break;
                receive(frame, now);
            }
            if ((!ready || pendingNonce != null) && now >= responseDeadline) throw new IOException("Discord response timeout");
            if (expectedPong != null && now >= pongDeadline) throw new IOException("Discord heartbeat timeout");
            request = desired.get();
            if (!request.active() || !sameConnection(request)) { clearAndClose(); return; }
            if (!ready) return;

            boolean changed = !Objects.equals(sent, request.presence());
            boolean redact = sent != null && (
                    !sent.avatarNickname().isEmpty() && request.presence().avatarNickname().isEmpty()
                    || !sent.serverIconAddress().isEmpty() && request.presence().serverIconAddress().isEmpty()
                    || sent.state().contains("♫") && !request.presence().state().contains("♫"));
            // Normal changes are coalesced without clearing the visible activity.
            // Privacy reductions replace the full payload immediately, including during an old ACK.
            if (redact || pendingNonce == null && now >= nextPublish && (changed || now >= nextRefresh)) {
                if (!request.equals(desired.get())) return;
                publish(request.presence(), now);
                nextPublish = now + UPDATE_INTERVAL;
                nextRefresh = now + 60_000_000_000L;
            }
            if (expectedPong == null && now >= nextPing) {
                expectedPong = Long.toString(++nonce).getBytes(StandardCharsets.UTF_8);
                ipc.write(encode(PING, expectedPong));
                pongDeadline = now + RESPONSE_TIMEOUT; nextPing = now + 15_000_000_000L;
            }
        } catch (IOException | RuntimeException | LinkageError error) {
            // Discord replies can contain user information. Do not log payloads, nicknames or paths.
            clearAndClose();
            retryAt = now + retryDelay(failures);
            failures = Math.min(failures + 1, 6);
            status = Status.RETRYING;
        }
    }

    static long retryDelay(int failures) { return Math.min(10, 1L << Math.min(Math.max(0, failures), 4)) * 1_000_000_000L; }
    private boolean sameConnection(Request request) {
        return generation == request.generation() && applicationId.equals(request.applicationId());
    }
    private void receive(Frame frame, long now) throws IOException {
        switch (frame.opcode()) {
            case PING -> ipc.write(encode(PONG, frame.payload()));
            case PONG -> { if (Arrays.equals(expectedPong, frame.payload())) expectedPong = null; }
            case CLOSE -> throw new IOException("Discord closed IPC");
            case FRAME -> {
                var json = frame.json();
                if ("ERROR".equals(string(json, "evt"))) throw new IOException("Discord rejected RPC");
                if (!ready && "READY".equals(string(json, "evt")) && "DISPATCH".equals(string(json, "cmd"))) {
                    ready = true; nextPing = now + 15_000_000_000L;
                } else if (ready && pendingNonce != null && pendingNonce.equals(string(json, "nonce"))
                        && "SET_ACTIVITY".equals(string(json, "cmd"))) {
                    pendingNonce = null; failures = 0; status = Status.CONNECTED;
                }
            }
            default -> throw new IOException("Unexpected Discord opcode");
        }
    }
    private void publish(DiscordPresence presence, long now) throws IOException {
        pendingNonce = Long.toString(++nonce);
        ipc.write(encode(FRAME, activity(pid, pendingNonce, presence)));
        sent = presence; responseDeadline = now + RESPONSE_TIMEOUT; status = Status.UPDATING;
    }
    private void clearAndClose() {
        if (ipc != null) {
            // Best effort SET_ACTIVITY(null), then always close. Broken pipes are cleared by Discord on EOF.
            try { if (ready) ipc.write(encode(FRAME, activity(pid, Long.toString(++nonce), null))); }
            catch (IOException | RuntimeException | LinkageError ignored) { }
            try { ipc.close(); } catch (IOException | RuntimeException | LinkageError ignored) { }
        }
        ipc = null; reader = null; sent = null; ready = false; pendingNonce = null;
        expectedPong = null; nextPublish = 0;
    }
    @Override public void close() { closed = true; clearAndClose(); status = Status.STOPPED; }
}
