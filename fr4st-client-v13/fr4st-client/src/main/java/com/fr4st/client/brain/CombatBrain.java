package com.fr4st.client.brain;

import com.fr4st.client.PerformanceTracker;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shared, deterministic combat-state estimator used by every melee/aerial kit.
 * It stores short-lived observations only; long-term per-kit outcomes remain in PerformanceTracker.
 */
public final class CombatBrain {
    public enum Phase { SEARCH, APPROACH, CONTROL, DEFEND, COMMIT, RECOVER, DISENGAGE }

    public record Snapshot(
            Phase phase, double distance, double preferredRange, double rangeError,
            double targetClosingSpeed, double lateralSpeed, double alignment,
            boolean targetAirborne, boolean playerAirborne, boolean targetSwinging,
            boolean fallingStrikeWindow, boolean opening, double healthRatio) {}

    private Snapshot latest = new Snapshot(Phase.SEARCH, 0, 3, 0, 0, 0, 0,
            false, false, false, false, false, 1);
    private double smoothRangeError;
    private double smoothClosing;
    private double smoothLateral;
    private long samples;

    public Snapshot update(LocalPlayer player, LivingEntity target, double preferredRange) {
        if (player == null || target == null || !target.isAlive()) {
            latest = new Snapshot(Phase.SEARCH, 0, preferredRange, 0, 0, 0, 0,
                    false, false, false, false, false, 1);
            return latest;
        }

        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        double distance = player.distanceTo(target);
        Vec3 direction = toTarget.lengthSqr() < 1.0e-6 ? Vec3.ZERO : toTarget.normalize();
        Vec3 horizontal = new Vec3(direction.x, 0, direction.z);
        Vec3 targetVelocity = target.getDeltaMovement();
        Vec3 playerVelocity = player.getDeltaMovement();
        double closing = targetVelocity.subtract(playerVelocity).dot(horizontal);
        Vec3 side = new Vec3(-horizontal.z, 0, horizontal.x);
        double lateral = targetVelocity.subtract(playerVelocity).dot(side);
        double alignment = toTarget.lengthSqr() < 1.0e-6 ? 1 : player.getLookAngle().dot(direction);
        double error = distance - preferredRange;

        samples++;
        double alpha = samples < 8 ? 1.0 / samples : 0.125;
        smoothRangeError += alpha * (error - smoothRangeError);
        smoothClosing += alpha * (closing - smoothClosing);
        smoothLateral += alpha * (lateral - smoothLateral);

        boolean targetAirborne = !target.onGround();
        boolean playerAirborne = !player.onGround();
        boolean fallingStrike = playerAirborne && player.getDeltaMovement().y < -0.08
                && player.fallDistance > 1.0 && distance < 5.2;
        boolean opening = target.swinging || target.hurtTime > 0
                || targetAirborne && !playerAirborne;
        double healthRatio = player.getHealth() / Math.max(1.0f, player.getMaxHealth());

        Phase phase;
        if (healthRatio < 0.24 && distance > 2.5) phase = Phase.DISENGAGE;
        else if (fallingStrike) phase = Phase.COMMIT;
        else if (target.swinging && distance < preferredRange + 1.0) phase = Phase.DEFEND;
        else if (Math.abs(smoothRangeError) <= 0.85) phase = opening ? Phase.COMMIT : Phase.CONTROL;
        else if (smoothRangeError > 0) phase = Phase.APPROACH;
        else phase = Phase.RECOVER;

        latest = new Snapshot(phase, distance, preferredRange, smoothRangeError,
                smoothClosing, smoothLateral, alignment, targetAirborne, playerAirborne,
                target.swinging, fallingStrike, opening, healthRatio);
        return latest;
    }

    public Snapshot snapshot() { return latest; }

    /** Small bounded correction; it cannot override a kit's own validated range. */
    public double rangeCorrection() {
        return Math.max(-0.65, Math.min(0.65, -smoothRangeError * 0.18));
    }

    public boolean shouldPressure() {
        return latest.phase() == Phase.APPROACH || latest.phase() == Phase.COMMIT;
    }

    public boolean shouldDefend() {
        return latest.phase() == Phase.DEFEND || latest.phase() == Phase.DISENGAGE;
    }

    public boolean shouldCommitMace() {
        return latest.fallingStrikeWindow() && latest.alignment() > 0.90;
    }

    public boolean shouldChargeSpear() {
        return latest.distance() > latest.preferredRange() + 0.45
                || latest.targetAirborne() && latest.distance() > latest.preferredRange() - 0.4;
    }

    public void reset() {
        samples = 0;
        smoothRangeError = smoothClosing = smoothLateral = 0;
        latest = new Snapshot(Phase.SEARCH, 0, 3, 0, 0, 0, 0,
                false, false, false, false, false, 1);
    }
}
