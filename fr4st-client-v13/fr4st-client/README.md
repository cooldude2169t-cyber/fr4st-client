# FR4ST Client 0.2.0 — Minecraft 1.21.11 / Fabric

JDK 21. Build with Gradle 9.2+: `gradle build`; run the development client with `gradle runClient`. The project does not include a Gradle wrapper.

## Autopilot additions

- Added 20 selectable ruleset profiles in `AiProfile`, each with an explicit weapon controller and preferred combat range.
- Added seven persistent personality choices and saved AI settings in `config/fr4st-ai.json`.
- Added observed combat telemetry in `config/fr4st-performance.json`: aim alignment, preferred-range positioning, damage trade, engagements, target eliminations and player deaths.
- Added the HT1 Performance ClickGUI tab with selected-mode metrics, per-profile observed combat indices, sample counts, and threshold-based weakness hints.
- Target selection now scores distance, player-vs-mob priority, crosshair alignment, target health, and target retention.

## Important coverage boundaries

HT1 is a target, not a verified rank. Ratings remain `N/A` until observations exist; no synthetic results are inserted.

Profiles are selectable, but this client does not have server-side ruleset detection or objective APIs. BedWars, SkyWars, Bridge, KitPvP, SMP and custom-kit objective/economy/build logic is therefore not implemented merely by selecting a profile. Objective completion is explicitly unmeasured. Crystal, anchor, elytra, spear, mace and other combat handlers remain client-side heuristics and require controlled in-game validation.

The autopilot's existing authorization check permits only a singleplayer-hosted world. No multiplayer-server capability is claimed.

## Controls and data

- `K`: toggle autopilot; `End`: stop.
- `Right Shift`: ClickGUI.
- `config/fr4st-ai.json`: profile, personality, telemetry and reaction scale.
- `config/fr4st-performance.json`: observed per-profile metrics.
- `config/fr4st-stats.json`: legacy weapon-level combat statistics.

## Verification status

Not compiled or run in this environment: Gradle is not installed, and the archive contains no Gradle wrapper. Runtime behavior and the 1.21.11 mapping/API compatibility remain unverified. Test each ruleset in a controlled world before relying on the controller.
