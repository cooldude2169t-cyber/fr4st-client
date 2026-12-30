# Fr4st Client 0.3.0 — Minecraft 1.21.11 / Fabric

JDK 21 and Gradle 9.2. Build with `gradle clean build`; run the development client with `gradle runClient`. The GitHub Actions release workflow builds the remapped Fabric mod JAR when a `v*` tag is pushed.

## Autopilot

- 23 selectable practice profiles, including All-round Bot, Sword, Axe, Axe + Shield, Crystal, Anchor, Mace, Spear, Rocket Mace, Speed Mace, BedWars, SkyWars, UHC, Boxing, Sumo, Bridge, Combo, KitBot, SMP Combat and custom-kit duels.
- Seven selectable personalities, including an adaptive profile.
- Mace technique selector: Wind Charge, Smash Chain, Height Control, Counter and HT1 (combined practice pattern).
- Spear technique selector: Air Drain, Charge Pressure, Reach Control, Disengage and HT1 (combined practice pattern).
- Moving-target prediction with a configurable, clamped lead-time setting.
- HT1-style practice simulation: continuous lateral movement, occasional direction changes, tighter movement decisions and timed sprint-reset/jump-critical practice. This is a configurable style approximation, not a verified reproduction of any specific player's gameplay or a claim of HT1 skill.
- Four additional selectable HT1-inspired practice styles in the Autopilot style selector: Pressure (closer engagement), Orbit (more frequent lateral movement), Counter (reactive direction changes), and Combo (timing-focused engagement). These are configurable training patterns, not exact reproductions of a player or a guarantee of competitive skill.
- Bounded adaptive positioning and reaction-delay adjustments based only on observed telemetry. Learning is disabled by the GUI toggle and can be tuned through `config/fr4st-ai.json`.
- Optional arena-edge checks for profiles marked as arena-aware.
- Persistent settings in `config/fr4st-ai.json`.
- Named configuration snapshots with save/load/rename/duplicate/delete/reset and JSON import/export from the Profiles tab.
- Aerial spear pull-out and a shared rocket/speed mace dive cycle, tuned by `strafe`, `diveHeight`, `runUp` and `boostCooldown` in `config/fr4st.json`.
- Per-profile observed telemetry in `config/fr4st-performance.json`: aim alignment, preferred-range positioning, damage trade, engagements, target eliminations and player deaths.
- ClickGUI controls for profile, personality, telemetry, adaptive learning, edge safety, reaction scale and aim lead.
- HT1 Performance tab reports observed metrics and measured weakness hints; it does not claim a rank.

## Mode coverage and limitations

The All-round profile uses the existing mixed-weapon selection policy; Axe + Shield selects the axe handler, which can use an offhand shield between swings. The specialist profiles provide starting combat policies, not a complete implementation or mastery guarantee for each game.

BedWars, SkyWars and Bridge objective/economy/build logic is not implemented. The client has no server-side ruleset detection or objective APIs. Crystal, anchor, spear, mace, rocket-mace, speed-mace and other specialist handlers remain client-side heuristics and need controlled in-game validation. Mace and spear technique presets are practice approximations, not verified reproductions of named players or guaranteed competitive techniques. The standalone Elytra Bot profile was replaced by Rocket Mace Bot and Speed Mace Bot; existing aerial movement code remains available to those combined styles. Use the mode profile as a practice starting point and train the mode-specific objectives separately.

## Important boundaries

The autopilot is intentionally restricted to singleplayer-hosted worlds. It does not automate public multiplayer servers, bypass server protections, or provide anti-cheat evasion.

HT1 is a target, not a verified rank. Ratings remain `N/A` until observations exist; no synthetic results are inserted.

## Controls and data

- `K`: toggle autopilot; `End`: stop.
- `Right Shift`: ClickGUI.
- `config/fr4st-ai.json`: profile, personality, telemetry, adaptive-learning controls, aim lead and reaction scale.
- `config/fr4st-performance.json`: observed per-profile metrics.
- `config/fr4st-stats.json`: legacy weapon-level combat statistics.

## Verification status

Build verification is performed by the Java 21 / Gradle 9.2 GitHub Actions workflow. Runtime behaviour still requires in-game validation in a Minecraft 1.21.11 world. The release workflow will publish the remapped mod JAR only after a tag-triggered build succeeds.
