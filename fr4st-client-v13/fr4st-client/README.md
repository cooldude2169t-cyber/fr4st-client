# FR4ST Client 0.2.0 — Minecraft 1.21.11 / Fabric

JDK 21. Build with Gradle 9.2+: `gradle build`; run the development client with `gradle runClient`. The GitHub Actions release workflow builds the remapped Fabric mod JAR when a `v*` tag is pushed.

## Autopilot

- 20 selectable ruleset profiles, each with a weapon controller and preferred engagement range.
- Seven selectable personalities, including an adaptive profile.
- Moving-target prediction with a configurable, clamped lead-time setting.
- HT1-style practice simulation: continuous lateral movement, occasional direction changes, tighter movement decisions and timed sprint-reset/jump-critical practice. This is a configurable style approximation, not a verified reproduction of any specific player's gameplay or a claim of HT1 skill.
- Bounded adaptive positioning and reaction-delay adjustments based only on observed telemetry. Learning is disabled by the GUI toggle and can be tuned through `config/fr4st-ai.json`.
- Optional arena-edge checks for profiles marked as arena-aware.
- Persistent settings in `config/fr4st-ai.json`.
- Per-profile observed telemetry in `config/fr4st-performance.json`: aim alignment, preferred-range positioning, damage trade, engagements, target eliminations and player deaths.
- ClickGUI controls for profile, personality, telemetry, adaptive learning, edge safety, reaction scale and aim lead.
- HT1 Performance tab reports observed metrics and measured weakness hints; it does not claim a rank.

## Important boundaries

The autopilot is intentionally restricted to singleplayer-hosted worlds. It does not automate public multiplayer servers, bypass server protections, or provide anti-cheat evasion.

HT1 is a target, not a verified rank. Ratings remain `N/A` until observations exist; no synthetic results are inserted.

Profiles are starting policies, not proof of complete gamemode support. This client does not have server-side ruleset detection or objective APIs. BedWars, SkyWars, Bridge, KitPvP, SMP and custom-kit objective/economy/build logic is not implemented merely by selecting a profile. Objective completion is explicitly unmeasured. Crystal, anchor, elytra, spear, mace and other specialist handlers remain client-side heuristics and need controlled in-game validation.

## Controls and data

- `K`: toggle autopilot; `End`: stop.
- `Right Shift`: ClickGUI.
- `config/fr4st-ai.json`: profile, personality, telemetry, adaptive-learning controls, aim lead and reaction scale.
- `config/fr4st-performance.json`: observed per-profile metrics.
- `config/fr4st-stats.json`: legacy weapon-level combat statistics.

## Verification status

The code changes have been committed, but compilation and runtime behaviour have not yet been verified in a Minecraft 1.21.11 environment. Run `gradle clean build` and test each profile in a controlled singleplayer world before relying on it. The release workflow will publish the remapped mod JAR only after a tag-triggered build succeeds.
