package com.fr4st.client.brain;

/** High-level combat phase selection, independent of any particular weapon. */
public final class DecisionEngine {
    public CombatBrain.Phase decide(CombatState s, double preferredRange) {
        if (s.healthRatio() < 0.24 && s.distance() > 2.5) return CombatBrain.Phase.DISENGAGE;
        if (s.fallingStrikeWindow() && s.alignment() > 0.90) return CombatBrain.Phase.COMMIT;
        if (s.targetSwinging() && s.distance() < preferredRange + 1.0) return CombatBrain.Phase.DEFEND;
        if (Math.abs(s.rangeError()) <= 0.85) return s.opening()
                ? CombatBrain.Phase.COMMIT : CombatBrain.Phase.CONTROL;
        return s.rangeError() > 0 ? CombatBrain.Phase.APPROACH : CombatBrain.Phase.RECOVER;
    }
}
