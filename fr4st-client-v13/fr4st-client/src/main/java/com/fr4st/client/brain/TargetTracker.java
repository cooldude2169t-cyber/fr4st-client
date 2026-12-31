package com.fr4st.client.brain;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Builds a compact opponent model from observed movement and swing timing.
 * Signals are smoothed so one unusual tick does not rewrite the plan.
 */
public final class TargetTracker {
    public record Prediction(
            Vec3 position, Vec3 velocity, double closingSpeed, double lateralSpeed,
            double lateralBias, double directionChanges, double swingCadence,
            int ticksSinceSwing, double aggression) {}

    private double closingEma, lateralEma, lateralBias, directionChanges;
    private double swingCadence, aggression;
    private boolean initialized, wasSwinging;
    private int lastLateralSign, ticksSinceSwing = 100, ticksSinceObservedSwing;
    private int observedSwingCount;

    public Prediction update(LocalPlayer player, LivingEntity target) {
        Vec3 offset = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        Vec3 direction = offset.lengthSqr() < 1.0e-8 ? Vec3.ZERO : offset.normalize();
        Vec3 horizontal = new Vec3(direction.x, 0, direction.z);
        Vec3 relative = target.getDeltaMovement().subtract(player.getDeltaMovement());
        // Positive means the opponent is moving toward the player.
        double closing = -relative.dot(horizontal);
        double lateral = relative.dot(new Vec3(-horizontal.z, 0, horizontal.x));
        double alpha = initialized ? 0.22 : 1.0;

        closingEma += (closing - closingEma) * alpha;
        lateralEma += (lateral - lateralEma) * alpha;
        lateralBias += (lateral - lateralBias) * 0.12;
        aggression += ((Math.max(0.0, closing) - aggression) * 0.10);

        int sign = Math.abs(lateral) > 0.025 ? (lateral > 0 ? 1 : -1) : 0;
        if (sign != 0 && lastLateralSign != 0 && sign != lastLateralSign) {
            directionChanges += (1.0 - directionChanges) * 0.18;
        } else {
            directionChanges *= 0.94;
        }
        if (sign != 0) lastLateralSign = sign;

        ticksSinceSwing = Math.min(1000, ticksSinceSwing + 1);
        ticksSinceObservedSwing = Math.min(1000, ticksSinceObservedSwing + 1);
        if (target.swinging && !wasSwinging) {
            if (observedSwingCount > 0 && ticksSinceObservedSwing > 0) {
                swingCadence += (ticksSinceObservedSwing - swingCadence) * 0.25;
            }
            observedSwingCount++;
            ticksSinceObservedSwing = 0;
            ticksSinceSwing = 0;
        }
        wasSwinging = target.swinging;
        initialized = true;

        // Predict only a short distance ahead; longer extrapolation is unreliable in Minecraft.
        double leadTicks = Math.max(1.0, Math.min(3.0, 1.5 + Math.abs(lateralEma) * 5.0));
        return new Prediction(target.position().add(target.getDeltaMovement().scale(leadTicks)),
                target.getDeltaMovement(), closingEma, lateralEma, lateralBias,
                directionChanges, swingCadence, ticksSinceSwing, aggression);
    }

    public void reset() {
        initialized = false;
        wasSwinging = false;
        closingEma = lateralEma = lateralBias = directionChanges = aggression = swingCadence = 0;
        lastLateralSign = 0;
        ticksSinceSwing = 100;
        ticksSinceObservedSwing = observedSwingCount = 0;
    }
}
