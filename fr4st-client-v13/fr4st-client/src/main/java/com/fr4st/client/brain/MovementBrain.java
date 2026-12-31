package com.fr4st.client.brain;

/**
 * Stateful movement planner. It favours purposeful repositioning and short, stable
 * movement commitments over changing direction every tick.
 */
public final class MovementBrain {
    public record Intent(boolean approach, boolean retreat, int strafeDirection, boolean jump) {}

    private int strafeDirection = 1;
    private int strafeTicks;
    private int neutralTicks;
    private boolean initialized;

    public Intent decide(CombatState state, double preferredRange, boolean edgeSafe) {
        if (!edgeSafe) {
            strafeTicks = 0;
            neutralTicks = 0;
            return new Intent(false, true, 0, false);
        }

        double error = state.distance() - preferredRange;
        boolean pressured = state.opponentAggression() > 0.11
                && state.closingSpeed() > 0.08 && state.distance() < preferredRange + 1.2;
        boolean retreat = state.healthRatio() < 0.22 && state.distance() > 2.5
                || pressured && state.healthRatio() < 0.42 && state.targetSwinging();
        boolean approach = !retreat && error > 0.55;
        boolean closeControl = state.distance() < Math.max(2.2, preferredRange * 0.72);

        // Against a consistent strafe, take the opposite lane. Against a switch-heavy
        // opponent, shorten commitments so the bot can react without jittering each tick.
        if (!initialized || --strafeTicks <= 0) {
            initialized = true;
            strafeTicks = state.opponentDirectionChanges() > 0.35 ? 3
                    : state.targetSwinging() ? 5 : 9;
            double lateral = Math.abs(state.opponentLateralBias()) > 0.025
                    ? state.opponentLateralBias() : state.lateralSpeed();
            if (Math.abs(lateral) > 0.025) {
                strafeDirection = lateral > 0 ? -1 : 1;
            } else if (state.targetSwinging()) {
                strafeDirection = -strafeDirection;
            } else if (state.alignment() < 0.82) {
                strafeDirection = -strafeDirection;
            }
        }

        int strafe = closeControl && state.targetSwinging() ? 0 : strafeDirection;
        if (Math.abs(state.lateralSpeed()) < 0.018 && neutralTicks == 0
                && state.distance() > preferredRange + 1.0) neutralTicks = 2;
        if (neutralTicks > 0) {
            neutralTicks--;
            strafe = 0;
        }

        boolean cadenceThreat = state.opponentSwingCadence() >= 4
                && state.ticksSinceOpponentSwing() >= state.opponentSwingCadence() - 2
                && state.ticksSinceOpponentSwing() <= state.opponentSwingCadence();
        boolean jump = !state.playerAirborne() && (state.targetSwinging() || cadenceThreat)
                && state.distance() < Math.max(3.2, preferredRange + 0.4)
                && state.healthRatio() > 0.25;
        return new Intent(approach, retreat, strafe, jump);
    }

    public void reset() {
        strafeDirection = 1;
        strafeTicks = neutralTicks = 0;
        initialized = false;
    }
}
