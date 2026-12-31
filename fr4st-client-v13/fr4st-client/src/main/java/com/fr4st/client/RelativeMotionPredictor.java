package com.fr4st.client;

import net.minecraft.world.phys.Vec3;

/**
 * General-purpose constant-velocity relative-motion estimate.
 *
 * This class only describes geometric movement over a bounded time horizon.
 * It does not decide when to attack, interact, or trigger any game action.
 *
 * Positions are in blocks and velocities are in blocks per tick.
 * The estimate assumes both velocities remain constant during the horizon;
 * Minecraft gravity, drag, collisions, and player input can make real motion differ.
 */
final class RelativeMotionPredictor {
    private static final double VELOCITY_EPSILON_SQUARED = 1.0e-12;

    record Prediction(double etaTicks, double closestDistance, Vec3 relativePositionAtClosestApproach) {}

    private RelativeMotionPredictor() {}

    /**
     * Finds the continuous time of closest approach in [0, horizonTicks].
     * The result is not rounded to whole ticks, avoiding sampling gaps.
     *
     * @throws IllegalArgumentException when vectors or scalar inputs are invalid
     */
    static Prediction predict(
            Vec3 firstPosition,
            Vec3 firstVelocity,
            Vec3 secondPosition,
            Vec3 secondVelocity,
            double horizonTicks
    ) {
        requireFinite(firstPosition, "firstPosition");
        requireFinite(firstVelocity, "firstVelocity");
        requireFinite(secondPosition, "secondPosition");
        requireFinite(secondVelocity, "secondVelocity");
        if (!Double.isFinite(horizonTicks) || horizonTicks < 0.0) {
            throw new IllegalArgumentException("horizonTicks must be finite and non-negative");
        }

        Vec3 relativePosition = secondPosition.subtract(firstPosition);
        Vec3 relativeVelocity = secondVelocity.subtract(firstVelocity);
        double speedSquared = relativeVelocity.lengthSqr();

        double eta = 0.0;
        if (speedSquared > VELOCITY_EPSILON_SQUARED && horizonTicks > 0.0) {
            eta = clamp(-relativePosition.dot(relativeVelocity) / speedSquared, 0.0, horizonTicks);
        }

        Vec3 closest = relativePosition.add(relativeVelocity.scale(eta));
        return new Prediction(eta, closest.length(), closest);
    }

    private static void requireFinite(Vec3 vector, String name) {
        if (vector == null
                || !Double.isFinite(vector.x)
                || !Double.isFinite(vector.y)
                || !Double.isFinite(vector.z)) {
            throw new IllegalArgumentException(name + " must contain finite coordinates");
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
