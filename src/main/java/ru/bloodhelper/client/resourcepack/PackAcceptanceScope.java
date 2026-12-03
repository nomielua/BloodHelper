package ru.bloodhelper.client.resourcepack;

import java.util.Objects;
import java.util.UUID;

/**
 * Grants acceptance only during one synchronous, already-trusted pack push.
 * The caller verifies the server, source and cached content before entering;
 * this scope neither establishes trust nor changes Minecraft's saved preference.
 */
public final class PackAcceptanceScope {
    private static final ThreadLocal<UUID> ACCEPTING = new ThreadLocal<>();

    private PackAcceptanceScope() {}

    /** The action must call pushPack/pushLocalPack directly, not schedule asynchronous work. */
    public static void accepting(UUID id, Runnable action) {
        Objects.requireNonNull(id, "pack id");
        Objects.requireNonNull(action, "pack push");
        UUID previous = ACCEPTING.get();
        ACCEPTING.set(id);
        try {
            action.run();
        } finally {
            if (previous == null) ACCEPTING.remove();
            else ACCEPTING.set(previous);
        }
    }

    public static boolean matches(UUID id) {
        UUID current = ACCEPTING.get();
        return current != null && current.equals(id);
    }
}
