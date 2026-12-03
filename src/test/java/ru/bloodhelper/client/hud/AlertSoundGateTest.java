package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AlertSoundGateTest {
    @Test void burstAcrossChannelsProducesOneSignalAndDoesNotPostponeTheNext() {
        var gate = new AlertSoundGate();
        assertTrue(gate.acquire(1000));
        assertFalse(gate.acquire(1000));
        assertFalse(gate.acquire(1799));
        assertTrue(gate.acquire(1800));
    }
    @Test void newSessionAndClockResetDoNotInheritSuppression() {
        var gate = new AlertSoundGate();
        assertTrue(gate.acquire(1000));
        gate.clear(); assertTrue(gate.acquire(1001));
        assertTrue(gate.acquire(1));
    }
}
