package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeathObservationTest {
    @Test void capturesLastLivingTickOnceAndRearmsAfterRespawn() {
        DeathObservation<String> observation = new DeathObservation<>();
        Object player = new Object();
        assertNull(observation.sample(player, false, null));
        assertNull(observation.sample(player, true, "armor100"));
        assertNull(observation.sample(player, true, "armor20"));
        assertEquals("armor20", observation.sample(player, false, null));
        assertNull(observation.sample(player, false, null));
        Object respawn = new Object();
        assertNull(observation.sample(respawn, false, null));
        assertNull(observation.sample(respawn, true, "new armor"));
        assertEquals("new armor", observation.sample(respawn, false, null));
    }

    @Test void playerReplacementOrDisconnectCannotReuseAnEarlierLivingSnapshot() {
        DeathObservation<String> observation = new DeathObservation<>();
        observation.sample(new Object(), true, "old world");
        assertNull(observation.sample(new Object(), false, null));
        Object player = new Object();
        observation.sample(player, true, "old server");
        observation.reset();
        assertNull(observation.sample(player, false, null));
    }
}
