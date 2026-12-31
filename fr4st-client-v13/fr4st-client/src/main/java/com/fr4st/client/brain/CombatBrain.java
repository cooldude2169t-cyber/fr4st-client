package com.fr4st.client.brain;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;
import java.util.EnumMap;
import com.fr4st.client.brain.learning.KitLearning;
import com.fr4st.client.brain.learning.PerformanceMemory;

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
            boolean fallingStrikeWindow, boolean opening, double healthRatio,
            double opponentLateralBias, double opponentDirectionChanges,
            double opponentSwingCadence, int ticksSinceOpponentSwing, double opponentAggression) {}

    private Snapshot latest = new Snapshot(Phase.SEARCH, 0, 3, 0, 0, 0, 0,
            false, false, false, false, false, 1, 0, 0, 0, 100, 0);
    private double smoothRangeError;
    private double smoothClosing;
    private double smoothLateral;
    private long samples;
    private final DecisionEngine decisionEngine = new DecisionEngine();
    private final TargetTracker targetTracker = new TargetTracker();
    private final MovementBrain movementBrain = new MovementBrain();
    private final TechniqueEngine techniqueEngine = new TechniqueEngine();
    private final EquipmentManager equipmentManager = new EquipmentManager();
    private final KitLearning kitLearning = new KitLearning();
    private final EnumMap<KitLearning.Kit, PerformanceMemory> kitMemories =
            new EnumMap<>(KitLearning.Kit.class);
    private KitLearning.Kit activeKit;
    private UUID trackedTarget;
    private TargetTracker.Prediction latestPrediction;
    private int phaseTicks;

    public Snapshot update(LocalPlayer player, LivingEntity target, double preferredRange) {
        if (player == null || target == null || !target.isAlive()) {
            trackedTarget = null;
            resetSmoothing();
            latest = new Snapshot(Phase.SEARCH, 0, preferredRange, 0, 0, 0, 0,
                    false, false, false, false, false, 1, 0, 0, 0, 100, 0);
            return latest;
        }

        if (!target.getUUID().equals(trackedTarget)) {
            trackedTarget = target.getUUID();
            resetSmoothing();
            latest = new Snapshot(Phase.SEARCH, 0, preferredRange, 0, 0, 0, 0,
                    false, false, false, false, false, 1, 0, 0, 0, 100, 0);
        }

        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        double distance = player.distanceTo(target);
        Vec3 direction = toTarget.lengthSqr() < 1.0e-6 ? Vec3.ZERO : toTarget.normalize();
        TargetTracker.Prediction prediction = targetTracker.update(player, target);
        latestPrediction = prediction;
        double closing = prediction.closingSpeed();
        double lateral = prediction.lateralSpeed();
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
        // A target's active swing is a threat signal, not a punish opening.
        boolean opening = target.hurtTime > 0 || targetAirborne && !playerAirborne;
        double healthRatio = player.getHealth() / Math.max(1.0f, player.getMaxHealth());

        CombatState state = new CombatState(distance, smoothRangeError, smoothClosing,
                smoothLateral, alignment, healthRatio, targetAirborne, playerAirborne,
                target.swinging, fallingStrike, opening, prediction.lateralBias(),
                prediction.directionChanges(), prediction.swingCadence(),
                prediction.ticksSinceSwing(), prediction.aggression());
        if (activeKit != null) {
            PerformanceMemory activeMemory = memory(activeKit);
            activeMemory.observeDecision(alignment, smoothRangeError);
        }
        Phase proposed = decisionEngine.decide(state, preferredRange);
        // Require a phase to persist briefly before switching, except for urgent defensive
        // and confirmed falling-hit states. This prevents noisy one-tick oscillation.
        if (proposed == latest.phase()) {
            phaseTicks = Math.min(phaseTicks + 1, 20);
        } else if (proposed == Phase.DEFEND || proposed == Phase.DISENGAGE
                || proposed == Phase.COMMIT && fallingStrike) {
            phaseTicks = 0;
        } else if (phaseTicks >= 2 || latest.phase() == Phase.SEARCH) {
            phaseTicks = 0;
        } else {
            proposed = latest.phase();
            phaseTicks++;
        }
        Phase phase = proposed;

        latest = new Snapshot(phase, distance, preferredRange, smoothRangeError,
                smoothClosing, smoothLateral, alignment, targetAirborne, playerAirborne,
                target.swinging, fallingStrike, opening, healthRatio, prediction.lateralBias(),
                prediction.directionChanges(), prediction.swingCadence(),
                prediction.ticksSinceSwing(), prediction.aggression());
        return latest;
    }

    public Snapshot snapshot() { return latest; }

    /** Short-horizon target lead for aerial approach and strike alignment. */
    public Vec3 predictedTargetPoint(LivingEntity target) {
        if (target == null || latestPrediction == null) return target == null
                ? Vec3.ZERO : target.getBoundingBox().getCenter();
        return latestPrediction.position().add(0, target.getBbHeight() * 0.55, 0);
    }

    /** Small bounded correction; it cannot override a kit's own validated range. */
    public double rangeCorrection() {
        double learnedTrade = activeKit == null ? 0 : kitLearning.summary(activeKit).meanDamageTrade();
        double caution = learnedTrade < -1.0 ? 0.08 : learnedTrade > 1.0 ? -0.04 : 0.0;
        return Math.max(-0.65, Math.min(0.65, -smoothRangeError * 0.18 + caution));
    }

    public void recordKitOutcome(KitLearning.Kit kit, boolean success,
                                 double damageDealt, double damageTaken) {
        kitLearning.observe(kit, success, damageDealt, damageTaken);
        PerformanceMemory outcomeMemory = memory(kit);
        outcomeMemory.observeDecision(latest.alignment(), latest.rangeError());
        outcomeMemory.recordOutcome(damageDealt - damageTaken);
    }

    public KitLearning.Summary kitSummary(KitLearning.Kit kit) {
        return kitLearning.summary(kit);
    }

    public void setActiveKit(KitLearning.Kit kit) { activeKit = kit; }

    public PerformanceMemory performanceMemory() {
        return activeKit == null ? null : memory(activeKit);
    }

    public PerformanceMemory performanceMemory(KitLearning.Kit kit) {
        return kit == null ? null : memory(kit);
    }

    private PerformanceMemory memory(KitLearning.Kit kit) {
        return kitMemories.computeIfAbsent(kit, ignored -> new PerformanceMemory());
    }

    public boolean selectEquipment(LocalPlayer player, java.util.function.Predicate<net.minecraft.world.item.ItemStack> wanted) {
        return equipmentManager.select(player, wanted);
    }

    public MovementBrain.Intent movementIntent(boolean edgeSafe) {
        CombatState state = new CombatState(latest.distance(), latest.rangeError(),
                latest.targetClosingSpeed(), latest.lateralSpeed(), latest.alignment(),
                latest.healthRatio(), latest.targetAirborne(), latest.playerAirborne(),
                latest.targetSwinging(), latest.fallingStrikeWindow(), latest.opening(),
                latest.opponentLateralBias(), latest.opponentDirectionChanges(),
                latest.opponentSwingCadence(), latest.ticksSinceOpponentSwing(),
                latest.opponentAggression());
        return movementBrain.decide(state, latest.preferredRange(), edgeSafe);
    }

    public boolean techniqueEligible(TechniqueEngine.Technique technique,
                                     boolean hasRequiredItems, boolean cooldownReady) {
        CombatState state = new CombatState(latest.distance(), latest.rangeError(),
                latest.targetClosingSpeed(), latest.lateralSpeed(), latest.alignment(),
                latest.healthRatio(), latest.targetAirborne(), latest.playerAirborne(),
                latest.targetSwinging(), latest.fallingStrikeWindow(), latest.opening(),
                latest.opponentLateralBias(), latest.opponentDirectionChanges(),
                latest.opponentSwingCadence(), latest.ticksSinceOpponentSwing(),
                latest.opponentAggression());
        return techniqueEngine.eligible(technique, state, hasRequiredItems, cooldownReady);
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

    private void resetSmoothing() {
        samples = 0;
        smoothRangeError = smoothClosing = smoothLateral = 0;
        targetTracker.reset();
        latestPrediction = null;
        movementBrain.reset();
        phaseTicks = 0;
    }

    public void reset() {
        resetSmoothing();
        trackedTarget = null;
        latest = new Snapshot(Phase.SEARCH, 0, 3, 0, 0, 0, 0,
                false, false, false, false, false, 1, 0, 0, 0, 100, 0);
    }
}
