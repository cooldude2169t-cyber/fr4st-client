package com.fr4st.client.brain;

/** Immutable observations consumed by kit-specific decision logic. */
public record CombatState(
        double distance, double rangeError, double closingSpeed, double lateralSpeed,
        double alignment, double healthRatio, boolean targetAirborne,
        boolean playerAirborne, boolean targetSwinging, boolean fallingStrikeWindow,
        boolean opening) {
    public static CombatState empty() {
        return new CombatState(0, 0, 0, 0, 0, 1, false, false, false, false, false);
    }
}
