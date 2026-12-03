package ru.bloodhelper.client.resourcepack;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class PackAcceptanceScopeTest {
    @Test void acceptsOnlyTheScopedUuidAndLeavesNoPersistentPermission() {
        UUID trusted = UUID.randomUUID(), unrelated = UUID.randomUUID();
        assertFalse(PackAcceptanceScope.matches(trusted));
        PackAcceptanceScope.accepting(trusted, () -> {
            assertTrue(PackAcceptanceScope.matches(UUID.fromString(trusted.toString())));
            assertFalse(PackAcceptanceScope.matches(unrelated));
            assertFalse(PackAcceptanceScope.matches(null));
        });
        assertFalse(PackAcceptanceScope.matches(trusted));
    }

    @Test void nestedPushRestoresOuterPermissionEvenWhenTheInnerPushFails() {
        UUID outer = UUID.randomUUID(), inner = UUID.randomUUID();
        PackAcceptanceScope.accepting(outer, () -> {
            assertThrows(IllegalStateException.class, () -> PackAcceptanceScope.accepting(inner, () -> {
                assertTrue(PackAcceptanceScope.matches(inner));
                assertFalse(PackAcceptanceScope.matches(outer));
                throw new IllegalStateException("fixture push failure");
            }));
            assertTrue(PackAcceptanceScope.matches(outer));
            assertFalse(PackAcceptanceScope.matches(inner));
        });
        assertFalse(PackAcceptanceScope.matches(outer));
    }

    @Test void failedPushDoesNotLeakAcceptanceToLaterPackets() {
        UUID id = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> PackAcceptanceScope.accepting(id, () -> {
            throw new IllegalStateException("fixture push failure");
        }));
        assertFalse(PackAcceptanceScope.matches(id));
        assertThrows(NullPointerException.class, () -> PackAcceptanceScope.accepting(id, null));
        assertFalse(PackAcceptanceScope.matches(id));
    }

    @Test void asynchronousWorkDoesNotInheritTheTrustedScope() {
        UUID id = UUID.randomUUID();
        AtomicBoolean inherited = new AtomicBoolean(true);
        PackAcceptanceScope.accepting(id, () -> {
            Thread other = new Thread(() -> inherited.set(PackAcceptanceScope.matches(id)), "pack-scope-fixture");
            other.start();
            try { other.join(2000); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new AssertionError(interrupted); }
            assertFalse(other.isAlive());
            assertTrue(PackAcceptanceScope.matches(id));
        });
        assertFalse(inherited.get());
        assertFalse(PackAcceptanceScope.matches(id));
    }
}
