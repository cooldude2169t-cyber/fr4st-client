package com.fr4st.client.brain;

/** High-level combat phase selection, independent of any particular weapon. */
public final class DecisionEngine {
    public CombatBrain.Phase decide(CombatState s, double preferredRange) {
        if (s.healthRatio() < 0.24 && s.distance() > 2.5) return CombatBrain.Phase.DISENGAGE;
        if (s.fallingStrikeWindow() && s.alignment() > 0.90) return CombatBrain.Phase.COMMIT;

        boolean immediateThreat = s.targetSwinging() && s.distance() < preferredRange + 1.0;
        boolean rushingThreat = s.opponentAggression() > 0.14 && s.closingSpeed() > 0.12
                && s.distance() < preferredRange + 0.7;
        if (immediateThreat || rushingThreat) return CombatBrain.Phase.DEFEND;

        boolean punishWindow = s.opening() && s.alignment() > 0.78
                && s.distance() <= preferredRange + 0.8;
        if (punishWindow) return CombatBrain.Phase.COMMIT;

        if (Math.abs(s.rangeError()) <= 0.85) return CombatBrain.Phase.CONTROL;
        return s.rangeError() > 0 ? CombatBrain.Phase.APPROACH : CombatBrain.Phase.RECOVER;
    }
}
