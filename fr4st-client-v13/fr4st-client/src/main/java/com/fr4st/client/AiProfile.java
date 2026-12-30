package com.fr4st.client;

/** Explicit practice profiles. Values are conservative starting policies, not skill guarantees. */
public enum AiProfile {
    ALL_ROUND_PVP("All-round Bot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_PVP("Mace Bot", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_PVP("Spear Bot", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    SWORD_PVP("Sword Bot", SwordAutopilot.Weapon.SWORD, 2.8, false),
    AXE_PVP("Axe Bot", SwordAutopilot.Weapon.AXE, 2.8, false),
    AXE_SHIELD_PVP("Axe + Shield Bot", SwordAutopilot.Weapon.AXE, 2.8, false),
    CRYSTAL_PVP("Crystal Bot", SwordAutopilot.Weapon.CRYSTAL, 3.5, false),
    ANCHOR_PVP("Anchor Bot", SwordAutopilot.Weapon.ANCHOR, 3.5, false),
    ROCKET_MACE_PVP("Rocket Mace Bot", SwordAutopilot.Weapon.ROCKET_MACE, 8.0, false),
    SPEED_MACE_PVP("Speed Mace Bot", SwordAutopilot.Weapon.SPEED_MACE, 10.0, false),
    MIXED_WEAPON_PVP("Mixed Weapon Bot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    MACE_DUELS("Mace Duels", SwordAutopilot.Weapon.MACE, 3.2, false),
    SPEAR_DUELS("Spear Duels", SwordAutopilot.Weapon.SPEAR, 4.0, false),
    BEDWARS("BedWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    SKYWARS("SkyWars", SwordAutopilot.Weapon.SWORD, 3.0, true),
    UHC("UHC", SwordAutopilot.Weapon.UHC, 3.0, false),
    BOXING("Boxing", SwordAutopilot.Weapon.BOXING, 2.4, false),
    SUMO("Sumo", SwordAutopilot.Weapon.SUMO, 2.2, true),
    BRIDGE("Bridge", SwordAutopilot.Weapon.SWORD, 2.8, true),
    COMBO("Combo", SwordAutopilot.Weapon.SWORD, 2.8, false),
    KIT_PVP("KitBot", SwordAutopilot.Weapon.MIXED, 3.2, false),
    SMP_COMBAT("SMP Combat", SwordAutopilot.Weapon.MIXED, 3.2, false),
    CUSTOM_KIT_DUELS("Custom Kit Duels", SwordAutopilot.Weapon.MIXED, 3.2, false);

    public final String label;
    public final SwordAutopilot.Weapon weapon;
    public final double preferredRange;
    public final boolean arenaAwareness;

    /** Local practice objective shown in the coaching panel; it does not control combat inputs. */
    public String practiceFocus() {
        return switch (this) {
            case MACE_PVP, MACE_DUELS -> "Mace: review drop timing, safe recovery and hit confirmation.";
            case SPEAR_PVP, SPEAR_DUELS -> "Spear: practise charge timing, spacing and controlled disengages.";
            case SWORD_PVP, COMBO -> "Sword: review aim alignment, spacing and attack cooldown discipline.";
            case AXE_PVP, AXE_SHIELD_PVP -> "Axe: practise shield-matchup awareness and deliberate spacing.";
            case CRYSTAL_PVP -> "Crystal: practise safe arena awareness and review placement decisions.";
            case ANCHOR_PVP -> "Anchor: review safe positioning and resource awareness in a local test world.";
            case ROCKET_MACE_PVP -> "Rocket mace: review flight control, safe landing zones and recovery.";
            case SPEED_MACE_PVP -> "Speed mace: review route consistency, landing control and recovery.";
            case MIXED_WEAPON_PVP, ALL_ROUND_PVP, KIT_PVP, SMP_COMBAT, CUSTOM_KIT_DUELS ->
                    "Mixed kit: review weapon selection, spacing and defensive decisions.";
            case BEDWARS, BRIDGE -> "Objective mode: practise route planning, edge awareness and objective focus.";
            case SKYWARS -> "SkyWars: practise safe movement, resource checks and positioning.";
            case UHC -> "UHC: practise resource awareness, healing decisions and spacing.";
            case BOXING -> "Boxing: review tracking, cooldown rhythm and controlled movement.";
            case SUMO -> "Sumo: practise edge awareness, safe approaches and recovery.";
        };
    }

    AiProfile(String label, SwordAutopilot.Weapon weapon, double preferredRange, boolean arenaAwareness) {
        this.label = label;
        this.weapon = weapon;
        this.preferredRange = preferredRange;
        this.arenaAwareness = arenaAwareness;
    }
}
