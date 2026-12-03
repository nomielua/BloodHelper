package ru.bloodhelper.client.gui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RenderMetricsTest {
    @Test void averagesOnlyRealSamplesAndReplacesOldestAtCapacity() {
        var samples = new RenderMetrics.Samples(3);
        assertTrue(Double.isNaN(samples.meanMillis()));
        samples.add(1_000_000); samples.add(2_000_000); samples.add(3_000_000);
        assertEquals(2, samples.meanMillis());
        samples.add(10_000_000);
        assertEquals(3, samples.size());
        assertEquals(5, samples.meanMillis());
    }
    @Test void ignoresClockReversalAndSuspensionAndClearsWithoutStaleSamples() {
        var samples = new RenderMetrics.Samples(2);
        samples.add(4_000_000); samples.add(-10); samples.add(60_000_000_000L);
        assertEquals(1, samples.size());
        assertEquals(4, samples.meanMillis());
        samples.clear();
        assertEquals(0, samples.size());
        assertTrue(Double.isNaN(samples.meanMillis()));
        samples.add(0);
        assertEquals(0, samples.meanMillis());
    }
}
