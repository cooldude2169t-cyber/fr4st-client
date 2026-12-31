# Combat brain

This package contains the modular combat decision system. Keep Minecraft input application in
`SwordAutopilot` / kit controllers; keep state estimation, decisions and reusable logic here.

## Components

- `CombatBrain`: shared per-tick coordinator and combat snapshot.
- `CombatState`: immutable observations for one decision.
- `TargetTracker`: smoothed relative movement and short-horizon target prediction.
- `DecisionEngine`: shared high-level phase selection.
- `MovementBrain`: movement intent generation, with edge-safety input.
- `TechniqueEngine`: named technique catalogue and generic eligibility gates. Technique names
  are not proof of completed execution; each technique needs a verified kit-specific executor.
- `EquipmentManager`: hotbar lookup and explicit item selection.
- `learning/KitLearning`: separate outcome counters for Mace, Rocket Mace, Speed Mace and Spear-Mace.
- `learning/PerformanceMemory`: bounded online performance averages.

Long-term persistence and GUI settings should be connected through the existing profile/config layer.
All game actions must continue to pass through the unpublished local single-player authorization gate.
