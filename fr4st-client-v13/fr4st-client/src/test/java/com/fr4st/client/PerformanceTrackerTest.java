package com.fr4st.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceTrackerTest {
    @Test
    void recentAimMovesTowardNewObservations() {
        PerformanceTracker.Record record = new PerformanceTracker.Record();

        for (int i = 0; i < 100; i++) {
            record.observe(true, 4.0, 2.0, 0.5);
        }
        assertTrue(record.ready());
        assertEquals(1.0, record.recentAim, 1.0e-9);

        for (int i = 0; i < 100; i++) {
            record.observe(false, -4.0, 0.0, 2.0);
        }

        assertTrue(record.recentAim < 0.1, "recent aim should reflect the newer samples");
        assertTrue(record.recentRangeError < -3.0, "recent range error should forget stale samples");
        assertTrue(record.recentTaken > record.recentDealt);
    }

    @Test
    void firstObservationInitializesMovingAveragesExactly() {
        PerformanceTracker.Record record = new PerformanceTracker.Record();

        record.observe(true, 2.5, 3.0, 1.0);

        assertEquals(1, record.recentSamples);
        assertEquals(1.0, record.recentAim);
        assertEquals(2.5, record.recentRangeError);
        assertEquals(3.0, record.recentDealt);
        assertEquals(1.0, record.recentTaken);
    }

    @Test
    void normalizeRepairsInvalidPersistedValues() {
        PerformanceTracker.Record record = new PerformanceTracker.Record();
        record.aimSamples = -4;
        record.spacingSamples = 10;
        record.aimAligned = Double.NaN;
        record.inPreferredRange = 99;
        record.damageDealt = Double.POSITIVE_INFINITY;
        record.damageTaken = -5;
        record.recentSamples = -1;
        record.recentAim = Double.NaN;
        record.recentRangeError = Double.NEGATIVE_INFINITY;
        record.recentDealt = -3;
        record.recentTaken = Double.NaN;

        record.normalize();

        assertEquals(0, record.aimSamples);
        assertEquals(0, record.aimAligned);
        assertEquals(10, record.inPreferredRange);
        assertEquals(0, record.damageDealt);
        assertEquals(0, record.damageTaken);
        assertEquals(0, record.recentSamples);
        assertEquals(0, record.recentAim);
        assertEquals(0, record.recentRangeError);
        assertEquals(0, record.recentDealt);
        assertEquals(0, record.recentTaken);
    }
}
