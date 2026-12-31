package com.fr4st.client.brain;

/** Immutable observations consumed by shared and kit-specific decision logic. */
public record CombatState(
        double distance, double rangeError, double closingSpeed, double lateralSpeed,
        double alignment, double healthRatio, boolean targetAirborne,
        boolean playerAirborne, boolean targetSwinging, boolean fallingStrikeWindow,
        boolean opening, double opponentLateralBias, double opponentDirectionChanges,
        double opponentSwingCadence, int ticksSinceOpponentSwing, double opponentAggression) {
    public static CombatState empty() {
        return new CombatState(0, 0, 0, 0, 0, 1, false, false, false, false,
                false, 0, 0, 0, 100, 0);
    }
}
