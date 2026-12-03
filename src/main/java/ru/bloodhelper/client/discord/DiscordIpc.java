package ru.bloodhelper.client.discord;

import java.io.IOException;
import java.nio.ByteBuffer;

/** All methods run on one worker. Reads never wait; writes are bounded and frame-atomic. */
interface DiscordIpc extends AutoCloseable {
    int read(ByteBuffer target) throws IOException;
    void write(byte[] frame) throws IOException;
    @Override void close() throws IOException;

    @FunctionalInterface interface Connector { DiscordIpc open() throws IOException; }
}
