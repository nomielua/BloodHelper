package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OptimizerSettingsTest {
    @Test void disabledModuleLeavesEveryOptimizationInactive() {
        var s = new OptimizerSettings().snapshot();
        assertFalse(s.signs()); assertFalse(s.hideGrass());
        assertFalse(s.disableEntityShadows()); assertFalse(s.decorativeParticles());
        assertFalse(s.hideSign(100000)); assertFalse(s.hideSignText(100000));
    }
    @Test void signGeometryAndTextHaveIndependentDistanceLimits() {
        var c = new OptimizerSettings(); c.enabled = true;
        var s = c.snapshot();
        assertFalse(s.hideSign(32*32)); assertTrue(s.hideSign(32*32+.01));
        assertFalse(s.hideSignText(16*16)); assertTrue(s.hideSignText(16*16+.01));
        assertFalse(s.hideSign(20*20)); assertTrue(s.hideSignText(20*20));
    }
    @Test void unavailableCameraDoesNotHideSigns() {
        var c = new OptimizerSettings(); c.enabled = true;
        assertFalse(c.snapshot().hideSign(Double.NaN));
        assertFalse(c.snapshot().hideSignText(Double.POSITIVE_INFINITY));
    }
    @Test void eachCheckboxCanBeDisabledWithoutDisablingOthers() {
        var c = new OptimizerSettings(); c.enabled = true;
        c.hideGrass = false; c.signs = false;
        var s = c.snapshot();
        assertFalse(s.hideGrass()); assertFalse(s.hideSign(100000));
        assertTrue(s.disableEntityShadows()); assertTrue(s.decorativeParticles());
        c.disableEntityShadows = false; c.decorativeParticles = false; c.signs = true;
        assertFalse(c.snapshot().disableEntityShadows()); assertFalse(c.snapshot().decorativeParticles());
        assertTrue(c.snapshot().hideSign(100000));
    }
    @Test void chunkWorkerSnapshotDoesNotChangeWithMutableSettings() {
        var c = new OptimizerSettings(); c.enabled = true;
        var snapshot = c.snapshot();
        c.enabled = false; c.hideGrass = false; c.signDistance = 64;
        assertTrue(snapshot.hideGrass()); assertTrue(snapshot.hideSign(33*33));
        assertFalse(c.snapshot().hideGrass());
    }
    @Test void editedDistancesStayBoundedEvenBeforeSaving() {
        var c = new OptimizerSettings(); c.enabled = true;
        c.signDistance = Integer.MIN_VALUE; c.signTextDistance = Integer.MAX_VALUE;
        assertEquals(16*16, c.snapshot().signDistanceSquared());
        assertEquals(16*16, c.snapshot().textDistanceSquared());
        c.sanitize(); assertEquals(16,c.signDistance); assertEquals(16,c.signTextDistance);
        c.signDistance = 1000; c.signTextDistance = -10; c.sanitize();
        assertEquals(64,c.signDistance); assertEquals(8,c.signTextDistance);
    }
}
