package com.fr4st.client.brain;

/** Deterministic mace decision layer, separated for repeatable tuning and evaluation. */
public final class MacePlanner {
    public enum Action { LAUNCH, STRIKE, APPROACH, HOLD, RETREAT }
    public record Plan(Action action, double approachRange, boolean useWindCharge,
                       boolean commitStrike, String reason) {}

    public Plan decide(CombatBrain.Snapshot state, double distance, boolean grounded,
                       double verticalVelocity, float fallDistance, boolean windReady,
                       boolean counterMode, boolean heightMode, boolean ht1Mode) {
        double baseRange = ht1Mode ? 2.65 : counterMode ? 3.15 : heightMode ? 2.25 : 1.9;
        double approachRange = Math.max(1.45, Math.min(3.65,
                baseRange - state.rangeError() * 0.12));
        boolean defensive = state.phase() == CombatBrain.Phase.DEFEND
                || state.phase() == CombatBrain.Phase.DISENGAGE;
        boolean validLaunch = grounded && windReady && !state.targetAirborne()
                && distance >= (ht1Mode ? 3.2 : 2.0)
                && distance < (heightMode ? 7.0 : ht1Mode ? 6.0 : counterMode ? 4.0 : 5.0)
                && (!counterMode || state.targetSwinging())
                && (!ht1Mode || !state.targetSwinging());
        boolean falling = !grounded && verticalVelocity < -0.035;
        boolean strike = falling && fallDistance > 0.8f && distance < 4.8 && !defensive
                && state.fallingStrikeWindow();
        if (strike) return new Plan(Action.STRIKE, approachRange, false, true, "falling-hit window");
        if (validLaunch && !defensive)
            return new Plan(Action.LAUNCH, approachRange, true, false, "wind-charge launch window");
        if (defensive && distance < approachRange + 0.35)
            return new Plan(Action.RETREAT, approachRange, false, false, "defensive reset");
        if (distance > approachRange + 0.25)
            return new Plan(Action.APPROACH, approachRange, false, false, "closing to mace range");
        return new Plan(Action.HOLD, approachRange, false, false, "holding strike spacing");
    }
}
