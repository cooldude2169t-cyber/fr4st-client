package com.fr4st.client.brain;

/** Technique catalogue and generic eligibility gates. Exact execution remains kit-specific. */
public final class TechniqueEngine {
    public enum Technique {
        PASS_THROUGH_BACKSTAB, PEARL_CATCH_SPEED, SLIME_BOOSTING,
        SPEAR_MOMENTUM_REACH, KNOCKBACK_DISPLACEMENT, SNEAK_STUNSLAMMING,
        LUNGE_HEIGHT, TRIPLE_SWAPPING, SIDE_CRITTING, HALF_TRIPLE_SWAPPING
    }

    public boolean eligible(Technique technique, CombatState state,
                            boolean hasRequiredItems, boolean cooldownReady) {
        if (!hasRequiredItems || !cooldownReady) return false;
        return switch (technique) {
            case LUNGE_HEIGHT, SLIME_BOOSTING -> state.playerAirborne() || state.targetAirborne();
            case KNOCKBACK_DISPLACEMENT, SIDE_CRITTING -> state.distance() < 5.0;
            case SNEAK_STUNSLAMMING -> state.fallingStrikeWindow() && state.distance() < 4.8;
            case SPEAR_MOMENTUM_REACH -> state.distance() > 2.5 && state.distance() < 6.0;
            case PASS_THROUGH_BACKSTAB -> state.distance() < 4.0 && state.opening();
            case PEARL_CATCH_SPEED, TRIPLE_SWAPPING, HALF_TRIPLE_SWAPPING -> state.opening();
        };
    }
}
