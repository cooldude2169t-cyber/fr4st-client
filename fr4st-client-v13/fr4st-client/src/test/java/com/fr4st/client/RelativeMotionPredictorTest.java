package com.fr4st.client;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RelativeMotionPredictorTest {
    private static final double EPSILON = 1.0e-9;

    @Test
    void findsContinuousHeadOnClosestApproach() {
        var result = RelativeMotionPredictor.predict(
                Vec3.ZERO, new Vec3(1, 0, 0),
                new Vec3(10, 0, 0), new Vec3(-1, 0, 0),
                8
        );

        assertEquals(5.0, result.etaTicks(), EPSILON);
        assertEquals(0.0, result.closestDistance(), EPSILON);
        assertEquals(0.0, result.relativePositionAtClosestApproach().length(), EPSILON);
    }

    @Test
    void handlesEqualVelocityWithoutDivisionByZero() {
        var result = RelativeMotionPredictor.predict(
                Vec3.ZERO, new Vec3(0.5, 0, 0),
                new Vec3(0, 3, 4), new Vec3(0.5, 0, 0),
                8
        );

        assertEquals(0.0, result.etaTicks(), EPSILON);
        assertEquals(5.0, result.closestDistance(), EPSILON);
    }

    @Test
    void clampsClosestApproachToHorizon() {
        var result = RelativeMotionPredictor.predict(
                Vec3.ZERO, Vec3.ZERO,
                new Vec3(10, 0, 0), new Vec3(-1, 0, 0),
                4
        );

        assertEquals(4.0, result.etaTicks(), EPSILON);
        assertEquals(6.0, result.closestDistance(), EPSILON);
    }

    @Test
    void doesNotLookBehindCurrentTimeWhenEntitiesAreSeparating() {
        var result = RelativeMotionPredictor.predict(
                Vec3.ZERO, new Vec3(-1, 0, 0),
                new Vec3(2, 0, 0), Vec3.ZERO,
                8
        );

        assertEquals(0.0, result.etaTicks(), EPSILON);
        assertEquals(2.0, result.closestDistance(), EPSILON);
    }

    @Test
    void zeroHorizonReturnsCurrentRelativePosition() {
        var result = RelativeMotionPredictor.predict(
                new Vec3(1, 2, 3), Vec3.ZERO,
                new Vec3(4, 6, 3), new Vec3(10, 0, 0),
                0
        );

        assertEquals(0.0, result.etaTicks(), EPSILON);
        assertEquals(5.0, result.closestDistance(), EPSILON);
    }

    @Test
    void rejectsNegativeOrNonFiniteHorizon() {
        assertThrows(IllegalArgumentException.class, () ->
                RelativeMotionPredictor.predict(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, -1));
        assertThrows(IllegalArgumentException.class, () ->
                RelativeMotionPredictor.predict(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Double.NaN));
    }

    @Test
    void rejectsNullOrNonFiniteVectors() {
        assertThrows(IllegalArgumentException.class, () ->
                RelativeMotionPredictor.predict(null, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 8));
        assertThrows(IllegalArgumentException.class, () ->
                RelativeMotionPredictor.predict(
                        new Vec3(Double.POSITIVE_INFINITY, 0, 0), Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 8));
    }
}
