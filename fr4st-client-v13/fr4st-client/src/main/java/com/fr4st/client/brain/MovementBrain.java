package com.fr4st.client.brain;

/** Converts combat observations into bounded movement intent; the caller applies key states. */
public final class MovementBrain {
    public record Intent(boolean approach, boolean retreat, int strafeDirection, boolean jump) {}

    public Intent decide(CombatState state, double preferredRange, boolean edgeSafe) {
        if (!edgeSafe) return new Intent(false, true, 0, false);
        boolean retreat = state.healthRatio() < 0.22 && state.distance() > 2.5;
        double error = state.distance() - preferredRange;
        boolean approach = !retreat && error > 0.45;
        int strafe = Math.abs(state.lateralSpeed()) > 0.04
                ? (state.lateralSpeed() > 0 ? -1 : 1) : 0;
        boolean jump = state.playerAirborne() ? false : state.targetSwinging() && state.distance() < 3.5;
        return new Intent(approach, retreat, strafe, jump);
    }
}
